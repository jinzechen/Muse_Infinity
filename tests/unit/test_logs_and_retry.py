"""全局运行日志与失败邮箱批量重试（临时数据库 + mock 注册执行）。"""
import time

from fastapi.testclient import TestClient


def _use_temp_db(tmp_path, monkeypatch):
    from backend.webui import db
    db.close_connections()
    monkeypatch.setattr(db, "DB_PATH", tmp_path / "logs_retry.db")
    db.init_db()
    return db


def test_global_log_snapshot_and_api_action_log(tmp_path, monkeypatch):
    _use_temp_db(tmp_path, monkeypatch)
    from backend.webui import log_bus
    from backend.webui.app import app

    client = TestClient(app)
    log_bus.clear()
    log_bus.publish("INFO", "test", "hello log")
    res = client.get("/api/logs")
    assert res.status_code == 200
    messages = [item["message"] for item in res.json()["items"]]
    assert "hello log" in messages

    saved = client.post("/api/settings/2fa", json={"base_url": "https://totp.example.test"})
    assert saved.status_code == 200
    messages = [item["message"] for item in client.get("/api/logs").json()["items"]]
    assert any("POST /api/settings/2fa" in m and "200" in m for m in messages)


def test_failed_email_listing_and_summary(tmp_path, monkeypatch):
    db = _use_temp_db(tmp_path, monkeypatch)
    from backend.webui.app import app

    def add_run(run_id, email, status, category="", error=""):
        db.create_run(run_id, email, str(tmp_path / f"{run_id}.log"))
        db.finish_run(run_id, status, error=error, category=category, stage="completion", email=email)

    add_run("r1", "failed@example.test", "failed", "server_rejected", "register-completion 403")
    add_run("r2", "failed@example.test", "failed", "pre_send_network", "timeout")
    add_run("r3", "cloud_mail_placeholder_1@placeholder.local", "failed", "failed", "x")
    add_run("r4", "success@example.test", "done")
    add_run("r5", "registered@example.test", "failed", "protocol_error", "x")
    add_run("r6", "done-after-fail@example.test", "failed", "server_rejected", "x")
    add_run("r7", "done-after-fail@example.test", "done")
    db.save_registered({"email": "registered@example.test", "status": "activated"})

    client = TestClient(app)
    res = client.get("/api/failed-emails").json()
    emails = [item["email"] for item in res["items"]]
    assert emails == ["failed@example.test"]
    item = res["items"][0]
    assert item["attempts"] == 2
    assert item["error_category"] == "pre_send_network"
    assert res["total"] == 1
    assert res["summary"]["total"] == 1
    assert res["summary"]["by_category"]["pre_send_network"] == 1

    search = client.get("/api/failed-emails?search=other").json()
    assert search["total"] == 0


def test_retry_controller_success_and_status(tmp_path, monkeypatch):
    _use_temp_db(tmp_path, monkeypatch)
    from backend.webui.failed_retry import CONTROLLER
    from backend.webui.app import app

    attempts = []

    def fake_start(self, email, options):
        attempts.append(email)
        return "run-1"

    monkeypatch.setattr(CONTROLLER, "_start_attempt", fake_start.__get__(CONTROLLER, type(CONTROLLER)))
    monkeypatch.setattr(CONTROLLER, "_wait_run", lambda run_id, timeout=1200: {
        "status": "done", "error": "", "error_category": "",
    })
    client = TestClient(app)
    res = client.post("/api/failed-emails/retry", json={
        "emails": ["failed@example.test"], "interval_seconds": 0, "max_attempts": 1, "concurrency": 1,
    })
    assert res.status_code == 200
    for _ in range(100):
        status = client.get("/api/failed-emails/retry/status").json()
        if status["state"] == "idle":
            break
        time.sleep(0.05)
    assert status["state"] == "idle"
    assert status["counts"]["success"] == 1
    assert attempts == ["failed@example.test"]


def test_retry_request_validation(tmp_path, monkeypatch):
    _use_temp_db(tmp_path, monkeypatch)
    from backend.webui.app import app
    client = TestClient(app)
    assert client.post("/api/failed-emails/retry", json={"emails": []}).status_code == 422
    assert client.post("/api/failed-emails/retry", json={"emails": ["a@b.test"], "concurrency": 9}).status_code == 422


def test_failed_email_delete_and_log_increment(tmp_path, monkeypatch):
    from backend.webui import log_bus
    from backend.webui.failed_retry import CONTROLLER
    from backend.webui.app import app

    db = _use_temp_db(tmp_path, monkeypatch)
    db.create_run("r1", "failed@example.test", str(tmp_path / "r1.log"))
    db.finish_run("r1", "failed", error="x", category="server_rejected", stage="completion", email="failed@example.test")
    db.create_run("r2", "other@example.test", str(tmp_path / "r2.log"))
    db.finish_run("r2", "failed", error="y", category="pre_send_network", stage="bootstrap", email="other@example.test")

    client = TestClient(app)
    res = client.post("/api/failed-emails/delete", json={"emails": ["failed@example.test"]})
    assert res.status_code == 200 and res.json()["deleted"] >= 1
    remaining = [item["email"] for item in client.get("/api/failed-emails").json()["items"]]
    assert remaining == ["other@example.test"]
    deleted_all = client.post("/api/failed-emails/delete", json={"all": True})
    assert deleted_all.status_code == 200
    assert client.get("/api/failed-emails").json()["total"] == 0
    assert client.post("/api/failed-emails/delete", json={}).status_code == 400

    log_bus.clear()
    first = log_bus.publish("INFO", "test", "one")
    second = log_bus.publish("INFO", "test", "two")
    after = client.get(f"/api/logs?after_id={first['id']}").json()["items"]
    assert [item["message"] for item in after] == ["two"]
    assert all(item["id"] > first["id"] for item in after)
