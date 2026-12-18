"""2FA 配置页、账号密钥生成与注册后自动配置（使用临时数据库与 mock Worker）。"""
from unittest.mock import Mock

import pytest
from fastapi.testclient import TestClient


def _use_temp_db(tmp_path, monkeypatch):
    from backend.webui import db

    db.close_connections()
    monkeypatch.setattr(db, "DB_PATH", tmp_path / "two_factor.db")
    db.init_db()
    return db


def test_totp_core_secret_and_links():
    from backend.core import totp

    secret = totp.generate_secret()
    assert len(secret) == 32
    assert totp.normalize_secret(secret.lower()) == secret
    assert totp.build_totp_link("https://totp.example.com/", secret) == \
        f"https://totp.example.com/tok/{secret}"
    uri = totp.build_otpauth_uri("user@example.test", secret)
    assert uri.startswith("otpauth://totp/")
    assert f"secret={secret}" in uri
    with pytest.raises(totp.TOTPError):
        totp.normalize_worker_url("not-a-url")
    with pytest.raises(totp.TOTPError):
        totp.build_totp_link("https://totp.example.com", "!!!")


def test_config_endpoints_default_and_validation(tmp_path, monkeypatch):
    db = _use_temp_db(tmp_path, monkeypatch)
    from backend.webui.app import app

    client = TestClient(app)
    res = client.get("/api/settings/2fa")
    assert res.status_code == 200
    body = res.json()
    assert body["config"] == {"base_url": "", "auto_configure": False}
    assert body["link_template"] == "/tok/<BASE32_SECRET>"

    bad = client.post("/api/settings/2fa", json={"base_url": "ftp://bad"})
    assert bad.status_code == 400

    saved = client.post("/api/settings/2fa", json={
        "base_url": "https://totp.example.test/", "auto_configure": True,
    })
    assert saved.status_code == 200
    assert saved.json()["config"] == {"base_url": "https://totp.example.test", "auto_configure": True}
    assert db.get_setting("totp_worker_url") == "https://totp.example.test"
    assert db.get_setting("totp_auto_configure") == "1"

    cleared = client.post("/api/settings/2fa", json={"base_url": "", "auto_configure": True})
    assert cleared.status_code == 400
    assert cleared.json()["detail"] == "开启自动配置 2FA 前请先填写 TOTP Worker 地址"


def test_worker_test_endpoint_uses_configured_url(tmp_path, monkeypatch):
    _use_temp_db(tmp_path, monkeypatch)
    from backend.webui.app import app
    from backend.webui.routes import settings as settings_route

    seen = []

    def fake_fetch(base_url, secret, timeout=8.0):
        seen.append((base_url, secret))
        return {"code": "123456", "remaining": 12}

    monkeypatch.setattr(settings_route.two_factor_service, "fetch_worker_code", fake_fetch)
    client = TestClient(app)
    saved = client.post("/api/settings/2fa", json={"base_url": "https://totp.example.test"})
    assert saved.status_code == 200
    res = client.post("/api/settings/2fa/test")
    assert res.status_code == 200
    assert "123456" in res.json()["message"]
    assert seen == [("https://totp.example.test", "JBSWY3DPEHPK3PXP")]


def test_configure_and_view_registered_two_factor(tmp_path, monkeypatch):
    db = _use_temp_db(tmp_path, monkeypatch)
    from backend.webui.app import app

    db.save_registered({"email": "user@example.test", "status": "activated", "session_token": "s"})
    db.set_setting("totp_worker_url", "https://totp.example.test")
    client = TestClient(app)

    listing = client.get("/api/registered").json()
    assert listing["items"][0]["has_2fa"] == 0
    assert listing["summary"]["two_factor"] == 0

    res = client.post("/api/registered/2fa", json={"emails": ["USER@example.test", "missing@example.test"]})
    assert res.status_code == 200
    results = res.json()["results"]
    payload = results["user@example.test"]
    assert payload["ok"] is True and payload["created"] is True
    assert payload["link"] == f"https://totp.example.test/tok/{payload['secret']}"
    assert payload["otpauth_uri"].startswith("otpauth://totp/")
    assert results["missing@example.test"]["ok"] is False

    listing = client.get("/api/registered").json()
    assert listing["items"][0]["has_2fa"] == 1
    assert listing["summary"]["two_factor"] == 1

    again = client.post("/api/registered/2fa", json={"emails": ["user@example.test"]}).json()
    assert again["results"]["user@example.test"]["created"] is False
    assert again["results"]["user@example.test"]["secret"] == payload["secret"]

    regenerated = client.post("/api/registered/2fa", json={
        "emails": ["user@example.test"], "regenerate": True,
    }).json()["results"]["user@example.test"]
    assert regenerated["created"] is True
    assert regenerated["secret"] != payload["secret"]

    viewed = client.get("/api/registered/user@example.test/2fa")
    assert viewed.status_code == 200
    assert viewed.json()["link"] == regenerated["link"]
    assert client.get("/api/registered/missing@example.test/2fa").status_code == 404
    assert client.post("/api/registered/2fa", json={"emails": []}).status_code == 422


def test_auto_configure_on_registration_success(tmp_path, monkeypatch):
    db = _use_temp_db(tmp_path, monkeypatch)
    from backend.webui.registration_outcomes import RegistrationOutcomes

    db.set_setting("totp_auto_configure", "1")
    log = Mock()

    class FakeResult:
        def __init__(self, email):
            self.email = email

        def to_db_dict(self):
            return {"email": self.email, "status": "activated", "stage": "done",
                    "account_id": "uid", "own_code": "", "used_invite_code": "",
                    "session_token": "s", "access_token": "a", "ip": ""}

    outcomes = RegistrationOutcomes("run-1", "new@example.test", pooled=False, db=db,
                                    emit_status=Mock(), log=log)
    outcomes.success(FakeResult("new@example.test"))
    first = db.get_registered("new@example.test")["totp_secret"]
    assert first and len(first) >= 16
    assert db.list_registered()[0]["has_2fa"] == 1

    # 再次保存同一账号不覆盖已有密钥
    outcomes.success(FakeResult("new@example.test"))
    assert db.get_registered("new@example.test")["totp_secret"] == first

    # 关闭开关后新账号不再自动配置
    db.set_setting("totp_auto_configure", "0")
    outcomes.success(FakeResult("plain@example.test"))
    assert not db.get_registered("plain@example.test")["totp_secret"]


def test_save_bound_two_factor_secret(tmp_path, monkeypatch):
    db = _use_temp_db(tmp_path, monkeypatch)
    from backend.webui.app import app

    db.save_registered({"email": "bound@example.test", "status": "activated", "session_token": "s"})
    db.set_setting("totp_worker_url", "https://totp.example.test")
    client = TestClient(app)
    res = client.post("/api/registered/bound@example.test/2fa/secret",
                      json={"secret": "jbswy3dpehpk3pxp", "factor_id": "muse"})
    assert res.status_code == 200
    body = res.json()
    assert body["bound"] is True and body["secret"] == "JBSWY3DPEHPK3PXP"
    assert body["link"] == "https://totp.example.test/tok/JBSWY3DPEHPK3PXP"
    row = db.get_registered("bound@example.test")
    assert row["totp_factor_id"] == "muse"
    assert client.post("/api/registered/bound@example.test/2fa/secret", json={"secret": "0000000000"}).status_code == 400
