"""失败邮箱批量重试控制器：复用原邮箱地址反复执行注册，直到成功或手动停止。"""
from __future__ import annotations

import logging
import queue
import threading
import time

from backend.mail.providers import MailProviderError, get_provider_class

from . import db, log_bus, registrar

logger = logging.getLogger("failed_retry")


class FailedRetryController:
    def __init__(self):
        self._lock = threading.RLock()
        self._state = "idle"
        self._stop_event = threading.Event()
        self._jobs: dict[str, dict] = {}
        self._order: list[str] = []
        self._threads: list[threading.Thread] = []
        self._options: dict = {}
        self._started_at = 0.0
        self._finished_at = 0.0

    def status(self) -> dict:
        with self._lock:
            jobs = [dict(self._jobs[e]) for e in self._order if e in self._jobs]
            counts = {"queued": 0, "running": 0, "retrying": 0, "success": 0, "failed": 0, "stopped": 0}
            for job in jobs:
                counts[job.get("status", "queued")] = counts.get(job.get("status", "queued"), 0) + 1
            return {
                "state": self._state,
                "started_at": self._started_at,
                "finished_at": self._finished_at,
                "total": len(jobs),
                "counts": counts,
                "jobs": jobs,
                "options": {k: self._options.get(k) for k in (
                    "interval_seconds", "max_attempts", "concurrency", "proxy",
                )},
            }

    def start(self, options: dict) -> dict:
        emails: list[str] = []
        seen = set()
        for raw in options.get("emails") or []:
            email = str(raw or "").strip().lower()
            if email and email not in seen:
                seen.add(email)
                emails.append(email)
        if not emails:
            return {"ok": False, "error": "请先勾选要重试的失败邮箱"}
        with self._lock:
            if self._state == "running":
                return {"ok": False, "error": "已有失败邮箱重试任务在运行，请先停止"}
            self._stop_event.clear()
            self._state = "running"
            self._options = dict(options)
            self._options["emails"] = emails
            self._order = list(emails)
            now = time.time()
            self._started_at = now
            self._finished_at = 0.0
            self._jobs = {
                email: {
                    "email": email, "status": "queued", "attempts": 0,
                    "run_id": "", "last_error": "", "updated_at": now,
                }
                for email in emails
            }
            concurrency = max(1, min(5, int(options.get("concurrency") or 2)))
            q: queue.Queue = queue.Queue()
            for email in emails:
                q.put(email)
            self._threads = []
            manager = threading.Thread(target=self._manage, args=(q, concurrency), daemon=True,
                                       name="failed-retry-manager")
            self._threads.append(manager)
            manager.start()
        log_bus.info("retry", f"失败邮箱批量重试已启动：{len(emails)} 个邮箱，并发 {concurrency}")
        return {"ok": True, **self.status()}

    def stop(self) -> dict:
        with self._lock:
            if self._state != "running":
                return {"ok": True, **self.status()}
            self._stop_event.set()
        log_bus.warning("retry", "已请求停止失败邮箱重试（等当前正在执行的注册结束后停止后续尝试）")
        return {"ok": True, **self.status()}

    def _manage(self, q: queue.Queue, concurrency: int):
        workers = []
        for index in range(min(concurrency, max(1, q.qsize()))):
            t = threading.Thread(target=self._worker, args=(q,), daemon=True,
                                 name=f"failed-retry-worker-{index}")
            t.start()
            workers.append(t)
            time.sleep(0.15)
        for t in workers:
            t.join()
        with self._lock:
            self._state = "idle"
            self._finished_at = time.time()
            counts = {"success": 0, "failed": 0, "stopped": 0}
            for job in self._jobs.values():
                st = job.get("status", "")
                if st in counts:
                    counts[st] += 1
        log_bus.info(
            "retry",
            f"失败邮箱重试结束：成功 {counts['success']} / 失败 {counts['failed']} / 停止 {counts['stopped']}",
        )
        db.close_thread_connections()

    def _worker(self, q: queue.Queue):
        while not self._stop_event.is_set():
            try:
                email = q.get_nowait()
            except queue.Empty:
                return
            try:
                self._run_job(email)
            except Exception as exc:  # 兜底，避免 worker 线程静默退出
                logger.exception("failed retry worker error: %s", exc)
                with self._lock:
                    job = self._jobs.get(email)
                    if job:
                        job.update(status="failed", last_error=str(exc)[:300], updated_at=time.time())

    def _update_job(self, email: str, **fields) -> dict:
        with self._lock:
            job = self._jobs.get(email) or {"email": email}
            job.update(fields)
            job["updated_at"] = time.time()
            self._jobs[email] = job
            return dict(job)

    def _run_job(self, email: str):
        options = dict(self._options)
        interval = max(0.0, float(options.get("interval_seconds") or 0))
        max_attempts = max(0, int(options.get("max_attempts") or 0))
        attempts = 0
        while not self._stop_event.is_set():
            if max_attempts and attempts >= max_attempts:
                self._update_job(email, status="failed", last_error=f"达到最大重试次数 {max_attempts}")
                log_bus.warning("retry", f"{email} 已达到最大重试次数 {max_attempts}，停止重试")
                return
            attempts += 1
            self._update_job(email, status="running", attempts=attempts, last_error="")
            log_bus.info("retry", f"第 {attempts} 次尝试注册：{email}")
            try:
                run_id = self._start_attempt(email, options)
                self._update_job(email, run_id=run_id)
                row = self._wait_run(run_id)
            except Exception as exc:
                message = str(exc)[:300]
                self._update_job(email, status="retrying", last_error=message)
                log_bus.error("retry", f"第 {attempts} 次尝试启动失败：{email} -> {message}")
                row = None
            if row is not None:
                if row.get("status") == "done":
                    self._update_job(email, status="success", last_error="")
                    log_bus.info("retry", f"✅ 重试成功：{email}（第 {attempts} 次尝试）")
                    return
                err = (row.get("error") or row.get("error_category") or "失败")[:300]
                self._update_job(email, status="retrying", last_error=err)
                log_bus.warning("retry", f"第 {attempts} 次尝试失败：{email} -> {err[:160]}")
            if max_attempts and attempts >= max_attempts:
                self._update_job(email, status="failed", last_error=f"达到最大重试次数 {max_attempts}")
                log_bus.warning("retry", f"{email} 达到最大重试次数 {max_attempts}，停止重试")
                return
            deadline = time.time() + interval
            while time.time() < deadline and not self._stop_event.is_set():
                time.sleep(0.2)
        self._update_job(email, status="stopped")

    def _start_attempt(self, email: str, options: dict) -> str:
        mail_source = db.get_setting("mail_source", db.DEFAULT_MAIL_SOURCE)
        stored_account = db.get_account(email)
        if stored_account:
            kind = (stored_account.get("kind") or mail_source).strip().lower()
            try:
                provider_cls = get_provider_class(kind)
            except MailProviderError:
                provider_cls = None
            if provider_cls and provider_cls.pooled:
                db.reset_to_available(email)
                account = db.claim_account(email)
                if not account:
                    raise RuntimeError(f"邮箱 {email} 无法重新从号池领取")
            else:
                account = {"email": email, "kind": kind, "reuse_email": True}
        else:
            try:
                provider_cls = get_provider_class(mail_source)
            except MailProviderError as exc:
                raise RuntimeError(str(exc)) from exc
            if provider_cls.pooled:
                raise RuntimeError(f"邮箱 {email} 不在号池中，无法重试")
            kind = mail_source
            account = {"email": email, "kind": kind, "reuse_email": True}

        run_options = {
            "email_mode": "pool",
            "otp_mode": "auto",
            "interactive": False,
            "proxy": options.get("proxy") or "",
            "otp_timeout": int(options.get("otp_timeout") or 120),
            "manual_timeout": 300,
            "lang": options.get("lang") or "ja",
            "impersonate": options.get("impersonate") or "chrome142",
            "send_caa": bool(options.get("send_caa", True)),
            "send_falco": bool(options.get("send_falco", True)),
            "resolve_ip": bool(options.get("resolve_ip", True)),
            "redeem_mode": options.get("redeem_mode") or "pool",
            "invite_code": "",
            "auto_pool_own_code": bool(options.get("auto_pool_own_code", True)),
            "mail_source": kind,
            "reuse_email": True,
        }
        run_options.setdefault("mail_settings", db.get_mail_settings())
        return registrar.start_registration(account, run_options)

    def _wait_run(self, run_id: str, timeout: int = 1200) -> dict:
        deadline = time.time() + timeout
        while time.time() < deadline:
            row = db.get_run(run_id)
            if row and row.get("status") in ("done", "failed"):
                return row
            if self._stop_event.is_set() and time.time() > deadline:
                break
            time.sleep(0.5)
        return {"status": "failed", "error": "等待任务结果超时", "error_category": "timeout"}


CONTROLLER = FailedRetryController()
