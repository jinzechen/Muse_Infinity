"""Cloud Mail（maillab/cloud-mail）自建邮箱 provider。

对接自部署的 Cloud Mail（基于 Cloudflare Workers）的开放 API：

    POST {base}/api/public/genToken   {email, password}     管理员换取公共 token
    POST {base}/api/public/addUser    {list:[{email,password}]}  （需 Authorization）创建邮箱用户
    POST {base}/api/public/emailList  {toEmail, num, size, timeSort}（需 Authorization）查邮件

能力：
    pooled=False   地址自己造（每个注册用新地址），不走号池
    ephemeral=True 每次新地址 → 被注册平台当作新用户

配置项（WebUI「邮箱配置」里动态渲染，不写死任何账号）：
    cm_url               Cloud Mail 站点根地址（如 https://mail.example.com，可不带 /api）
    cm_admin_email       管理员邮箱（wrangler.toml 里的 admin）
    cm_admin_password    管理员密码
    cm_domain            已配置 catch-all 的收件域名（如 example.com）
"""
from __future__ import annotations

import logging
import random
import string
import time
from datetime import datetime, timezone
from typing import Optional

from .base import ConfigField, MailProvider, extract_otp, register, validate_email
from backend.mail.logging import mail_logger

logger = mail_logger(__name__)


def _gen_local_part(rng: Optional[random.Random] = None, length: int = 10) -> str:
    r = rng or random
    return "".join(r.choices(string.ascii_lowercase + string.digits, k=length))


@register
class CloudMailProvider(MailProvider):
    """Cloud Mail 自建邮箱 provider。"""

    kind = "cloud_mail"
    display_name = "Cloud Mail（自建邮箱）"
    pooled = False
    ephemeral = True
    accepts_existing_account = False

    line_segments = 0
    import_hint = ""
    import_placeholder = ""

    config_fields = [
        ConfigField(
            "cm_url", "Cloud Mail 站点地址",
            placeholder="https://mail.example.com",
            help="Cloud Mail 站点根地址（不带末尾斜杠；会��动拼 /api）",
        ),
        ConfigField(
            "cm_admin_email", "管理员邮箱",
            placeholder="admin@example.com",
            help="Cloud Mail 的 admin 管理员邮箱",
        ),
        ConfigField(
            "cm_admin_password", "管理员密码", type="password",
            help="Cloud Mail 的 admin 管理员密码",
        ),
        ConfigField(
            "cm_domain", "收件域名",
            placeholder="example.com",
            help="Cloud Mail 已配置 catch-all 的收件域名",
        ),
    ]

    def __init__(
        self,
        api_url: str,
        admin_email: str,
        admin_password: str,
        domain: str,
        timeout: int = 20,
    ):
        api_url = (api_url or "").strip().rstrip("/")
        if not api_url:
            raise ValueError("Cloud Mail 站点地址不能为空")
        if not api_url.lower().startswith(("http://", "https://")):
            raise ValueError("Cloud Mail 站点地址必须以 http(s):// 开头")
        if not api_url.endswith("/api"):
            api_url = api_url + "/api"
        domain = (domain or "").strip().lower().lstrip("@")
        if not domain:
            raise ValueError("收件域名不能为空")
        if not admin_email or not admin_password:
            raise ValueError("管理员邮箱与密码不能为空")

        self.api_url = api_url
        self.admin_email = admin_email.strip()
        self.admin_password = admin_password
        self.domain = domain
        self.http_timeout = timeout

        self._token: str = ""
        self._current_email: str = ""
        self._reuse_email: str = ""
        self._seen_mail_ids: set = set()
        self._rng = random.Random()
        self.last_persona = None

        # 用 curl_cffi 模拟浏览器指纹（通过 Cloudflare 防护），失败退回 requests
        self._session = None
        try:
            from curl_cffi.requests import Session as CffiSession
            self._session = CffiSession(impersonate="chrome136")
            self._session.trust_env = False
        except Exception:
            import requests
            self._session = requests.Session()

    # ──────────────────────── 构造入口 ────────────────────────

    @classmethod
    def from_config(cls, settings: dict, account: Optional[dict] = None):
        api_url = (settings.get("cm_url") or "").strip()
        admin_email = (settings.get("cm_admin_email") or "").strip()
        admin_password = (settings.get("cm_admin_password") or "").strip()
        domain = (settings.get("cm_domain") or "").strip()
        if not api_url or not admin_email or not admin_password or not domain:
            raise RuntimeError(
                "Cloud Mail 未配置完整（缺 站点地址 / 管理员邮箱 / 管理员密码 / 收件域名），"
                "请去「邮箱配置」Tab 填写"
            )
        provider = cls(api_url=api_url, admin_email=admin_email, admin_password=admin_password, domain=domain)
        if isinstance(account, dict) and account.get("reuse_email"):
            reuse = str(account.get("email") or "").strip().lower()
            if reuse:
                if not reuse.endswith(f"@{provider.domain}"):
                    raise RuntimeError(f"邮箱 {reuse} 不属于 Cloud Mail 收件域名 {provider.domain}")
                provider._reuse_email = reuse
        return provider

    # ──────────────────────── HTTP 工具 ────────────────────────

    def _headers(self) -> dict:
        return {
            "accept": "application/json, text/plain, */*",
            "content-type": "application/json",
            "authorization": self._token,
        }

    def _post(self, path: str, payload: dict, timeout: Optional[int] = None):
        """POST JSON，返回 (status, json_dict)。"""
        url = f"{self.api_url}{path}"
        t = timeout or self.http_timeout
        try:
            resp = self._session.post(url, json=payload, headers=self._headers(), timeout=t)
            status = getattr(resp, "status_code", 0)
            text = getattr(resp, "text", "") or ""
            try:
                data = resp.json()
            except Exception:
                data = {}
            return status, data if isinstance(data, dict) else {}
        except Exception as e:
            logger.warning(f"[cloud_mail] POST {path} 异常: {e}")
            return 0, {}

    def _gen_token(self, force: bool = False) -> bool:
        """管理员邮箱+密码换公共 token（KV 里只保留一个公共 token，故缓存复用）。"""
        if self._token and not force:
            return True
        status, data = self._post(
            "/public/genToken",
            {"email": self.admin_email, "password": self.admin_password},
            timeout=self.http_timeout,
        )
        tok = ((data.get("data") or {}).get("token") or "").strip() if isinstance(data.get("data"), dict) else ""
        if data.get("code") == 200 and tok:
            self._token = tok
            logger.info("[cloud_mail] genToken 成功")
            return True
        logger.warning(f"[cloud_mail] genToken 失败: status={status} resp={str(data)[:200]}")
        self._token = ""
        return False

    def _authed_post(self, path: str, payload: dict):
        """带 token 的 POST；遇到 401 自动重新 genToken 重试一次。"""
        if not self._gen_token():
            return 0, {}
        status, data = self._post(path, payload)
        if data.get("code") == 401:
            if self._gen_token(force=True):
                status, data = self._post(path, payload)
        return status, data

    # ──────────────────────── 公共 API ────────────────────────

    def create_mailbox(self) -> str:
        """生成新地址并通过 /public/addUser 在 Cloud Mail 里建号；重试模式复用指定地址。"""
        if self._reuse_email:
            self._current_email = self._reuse_email
            self._seen_mail_ids = set()
            logger.info(f"[cloud_mail] 复用已有邮箱: {self._reuse_email}")
            return self._reuse_email
        last_err = ""
        for attempt in range(3):
            local = _gen_local_part(self._rng, length=10)
            email = f"{local}@{self.domain}"
            try:
                validate_email(email)
            except Exception as e:
                last_err = str(e)
                continue
            password = _gen_local_part(self._rng, length=16)
            status, data = self._authed_post(
                "/public/addUser",
                {"list": [{"email": email, "password": password}]},
            )
            if data.get("code") == 200:
                self._current_email = email
                self._seen_mail_ids = set()
                logger.info(f"[cloud_mail] 创建邮箱: {email}")
                return email
            last_err = f"status={status} resp={str(data)[:200]}"
            logger.warning(f"[cloud_mail] addUser 失败(第{attempt + 1}次): {last_err}")
            if data.get("code") == 401:
                break
        raise RuntimeError(f"Cloud Mail create_mailbox 失败: {last_err}")

    def _get_mails(self, email: str) -> list:
        """查询指定收件人的最新邮件。"""
        status, data = self._authed_post(
            "/public/emailList",
            {"toEmail": email, "num": 1, "size": 20, "timeSort": "desc"},
        )
        if data.get("code") != 200:
            logger.debug(f"[cloud_mail] emailList 返回 status={status} code={data.get('code')} msg={str(data)[:160]}")
            return []
        rows = data.get("data") or []
        if not isinstance(rows, list):
            return []
        # toEmail 在服务端是 LIKE 查询，这里精确过滤，避免模糊命中别的地址
        exact = [m for m in rows if str(m.get("toEmail") or "").strip().lower() == email.strip().lower()]
        return exact or rows

    @staticmethod
    def _mail_epoch(mail: dict) -> Optional[float]:
        """Cloud Mail 的 createTime 是 UTC 裸时间串 'YYYY-MM-DD HH:mm:ss'。"""
        raw = str(mail.get("createTime") or "").strip()
        if not raw:
            return None
        raw = raw.replace("T", " ").replace("Z", "").split(".")[0]
        try:
            dt = datetime.strptime(raw, "%Y-%m-%d %H:%M:%S")
        except Exception:
            return None
        return dt.replace(tzinfo=timezone.utc).timestamp()

    @staticmethod
    def _mail_body_text(mail: dict) -> str:
        parts = []
        for k in ("subject", "text", "content"):
            v = mail.get(k)
            if v:
                parts.append(str(v))
        return "\n".join(parts)

    def peek_otp(
        self,
        email_addr: str,
        issued_after: Optional[float] = None,
        wait: float = 0.0,
    ) -> Optional[str]:
        """非破坏性预读：收件箱里已有本轮的码就直接返回（不写 seen）。"""
        deadline = time.time() + max(0.0, float(wait))
        while True:
            try:
                for mail in sorted(self._get_mails(email_addr), key=lambda x: int(x.get("emailId") or 0), reverse=True):
                    mid = str(mail.get("emailId") or "")
                    if not mid or mid in self._seen_mail_ids:
                        continue
                    if issued_after is not None:
                        ts = self._mail_epoch(mail)
                        if ts is None or ts < issued_after - 2:
                            continue
                    otp = extract_otp(self._mail_body_text(mail))
                    if otp:
                        logger.info(f"[cloud_mail] 👀 预读命中 OTP={otp} (mail id={mid})")
                        return otp
            except Exception as e:
                logger.debug(f"[cloud_mail] peek 异常: {e}")
            if time.time() >= deadline:
                return None
            time.sleep(1)

    def wait_for_otp(
        self,
        email_addr: str,
        timeout: int = 120,
        issued_after: Optional[float] = None,
    ) -> str:
        """轮询 /public/emailList 等待 OTP（6 位数字）。"""
        timeout = max(int(timeout or 60), 15)
        deadline = time.time() + timeout
        logger.info(f"[cloud_mail] 等待 OTP -> {email_addr} (timeout={timeout}s)")

        # 起始快照：只把 issued_after 之前的旧信记入 seen
        try:
            for m in self._get_mails(email_addr):
                mid = str(m.get("emailId") or "")
                if not mid:
                    continue
                if issued_after is not None:
                    ts = self._mail_epoch(m)
                    if ts is not None and ts >= issued_after - 2:
                        continue
                self._seen_mail_ids.add(mid)
        except Exception as e:
            logger.warning(f"[cloud_mail] 初始邮件列表异常: {e}")

        while time.time() < deadline:
            try:
                for mail in sorted(self._get_mails(email_addr), key=lambda x: int(x.get("emailId") or 0), reverse=True):
                    mid = str(mail.get("emailId") or "")
                    if not mid or mid in self._seen_mail_ids:
                        continue
                    self._seen_mail_ids.add(mid)

                    if issued_after is not None:
                        ts = self._mail_epoch(mail)
                        if ts is not None and ts < issued_after - 2:
                            continue

                    otp = extract_otp(self._mail_body_text(mail))
                    if otp:
                        logger.info(f"[cloud_mail] ✅ OTP={otp} from mail id={mid}")
                        return otp
            except Exception as e:
                logger.warning(f"[cloud_mail] poll 异常: {e}")
            time.sleep(1.5)

        raise TimeoutError(f"Cloud Mail OTP timeout {timeout}s for {email_addr}")

    # ──────────────────────── 自检 ────────────────────────

    def self_test(self) -> dict:
        """WebUI「测试」按钮：验证站点 + 管理员账号可用。"""
        try:
            if not self._gen_token(force=True):
                return {"ok": False, "message": "genToken 失败（管理员邮箱或密码不对？）"}
            status, data = self._authed_post(
                "/public/emailList",
                {"toEmail": f"test@{self.domain}", "num": 1, "size": 1},
            )
            if data.get("code") == 200:
                return {"ok": True, "message": f"连接成功：Cloud Mail API 可用（域名 {self.domain}）"}
            return {"ok": False, "message": f"emailList 返回异常: {status} {str(data)[:160]}"}
        except Exception as e:
            return {"ok": False, "message": str(e)}
