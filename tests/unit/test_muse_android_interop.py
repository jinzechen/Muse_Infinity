"""Kongbai333/muse-android 账号包协议互操作（使用其公开合成 fixtures 与临时数据库）。"""
import base64
import json
from pathlib import Path

import pytest
from fastapi.testclient import TestClient

FIX = Path(__file__).parents[1] / "fixtures" / "muse-android"


def _pass(name: str) -> str:
    props = dict(
        line.split("=", 1) for line in (FIX / f"{name}.properties").read_text(encoding="utf-8").splitlines() if "=" in line
    )
    return base64.b64decode(props["passphrase_utf8_base64"]).decode("utf-8")


def _use_temp_db(tmp_path, monkeypatch):
    from backend.webui import db
    db.close_connections()
    monkeypatch.setattr(db, "DB_PATH", tmp_path / "muse_android.db")
    db.init_db()
    return db


@pytest.mark.parametrize("name", ["ascii", "unicode"])
def test_decrypts_official_muse_android_fixtures(name):
    from backend.webui.services import muse_android as m
    password = _pass(name)
    text = (FIX / f"{name}.muse-account").read_text(encoding="ascii")
    payload = m.decrypt_bundle(text, password)
    assert payload["format"] == "muse-account-payload"
    assert payload["accounts"][0]["name"] == "合成账号 A"
    cookie = payload["accounts"][0]["cookies"]["items"][0]
    assert cookie["name"] == "hatch_sess" and cookie["value"] == "SYNTHETIC_SESSION==%2F%3D%25+ONLY"
    assert payload["proxies"][0]["host"] == "proxy.example.invalid"


def test_wrong_password_and_tamper_rejected():
    from backend.webui.services import muse_android as m
    text = (FIX / "ascii.muse-account").read_text(encoding="ascii")
    with pytest.raises(m.MuseTransferError) as exc:
        m.decrypt_bundle(text, "WRONG-password-123")
    assert exc.value.code == "authentication"
    env = json.loads(text)
    env["ciphertext"] = env["ciphertext"][:-2] + ("AA" if not env["ciphertext"].endswith("AA") else "BB")
    with pytest.raises(m.MuseTransferError):
        m.decrypt_bundle(json.dumps(env), _pass("ascii"))
    with pytest.raises(m.MuseTransferError) as short:
        m.encrypt_payload({"a": 1}, "short")
    assert short.value.code == "password"


def test_export_bundle_matches_muse_android_schema_and_roundtrips(tmp_path, monkeypatch):
    from backend.webui.services import muse_android as m
    db = _use_temp_db(tmp_path, monkeypatch)
    db.save_registered({"email": "user@example.test", "session_token": "SYNTHETIC_TOKEN==%2F%3D%25+ONLY",
                        "cookie_header": "hatch_sess=SYNTHETIC_TOKEN==%2F%3D%25+ONLY", "status": "activated"})
    db.save_registered({"email": "nohs@example.test", "session_token": "", "cookie_header": "", "status": "activated"})
    rows = db.list_registered_by_emails(["user@example.test", "nohs@example.test"])
    result = m.export_rows_to_bundle(rows, password="SYNTHETIC-pass-2026",
                                     proxy="socks5://user:pass@proxy.example.test:1080")
    assert result["filename"] == "Muse-Accounts.muse-account"
    assert result["count"] == 1 and result["skipped"] == ["nohs@example.test"]
    payload = m.decrypt_bundle(result["content"], "SYNTHETIC-pass-2026")
    account = payload["accounts"][0]
    assert account["name"] == "user@example.test"
    assert account["network"] == {"mode": "proxy", "proxy_ref": "proxy-1",
                                  "bypass_policy": "strict", "source_force_proxy": None}
    assert payload["proxies"][0]["host"] == "proxy.example.test" and payload["proxies"][0]["protocol"] == "socks5"
    cookie = account["cookies"]["items"][0]
    assert cookie["name"] == "hatch_sess" and cookie["value"] == "SYNTHETIC_TOKEN==%2F%3D%25+ONLY"
    assert cookie["source_url"] == "https://muse.ai/" and cookie["session"] is True
    assert account["cookies"]["coverage_urls"] == ["https://muse.ai/"]

    one = [r for r in rows if r["email"] == "user@example.test"]
    no_proxy = m.export_rows_to_bundle(one, password="SYNTHETIC-pass-2026")
    p2 = m.decrypt_bundle(no_proxy["content"], "SYNTHETIC-pass-2026")
    assert p2["proxies"] == [] and p2["accounts"][0]["network"]["mode"] == "system"


def test_import_official_bundle_and_cookie_text_into_registered(tmp_path, monkeypatch):
    from backend.webui.services import muse_android as m
    db = _use_temp_db(tmp_path, monkeypatch)
    text = (FIX / "ascii.muse-account").read_text(encoding="ascii")
    res = m.import_bundle(db, text, _pass("ascii"), fallback_email="owner@example.test")
    assert res["count"] == 1 and res["errors"] == []
    row = res["imported"][0]
    assert row["email"] == "owner@example.test"
    assert row["proxy"] == "http://SYNTHETIC_USER_raw%2B%253D%3D:SYNTHETIC_ONLY@proxy.example.invalid:8080"
    cred = db.get_registered("owner@example.test")
    assert cred["session_token"] == "SYNTHETIC_SESSION==%2F%3D%25+ONLY"
    assert cred["cookie_header"].startswith("hatch_sess=SYNTHETIC_SESSION")
    assert cred["extra"]["muse_android"]["name"] == "合成账号 A"
    assert cred["extra"]["proxy"].startswith("http://")

    again = m.import_bundle(db, text, _pass("ascii"))
    assert again["imported"][0]["email"] == "owner@example.test"

    cookie = m.import_cookie_text(db, "Cookie: hatch_sess=COOKIE_TOKEN_1; hatch_vml=VM1",
                                 name="Cookie 账号", email="cookie@example.test",
                                 proxy="host.example.test:8080:user:pass")
    assert cookie["count"] == 1
    c_row = db.get_registered("cookie@example.test")
    assert c_row["session_token"] == "COOKIE_TOKEN_1"
    assert c_row["extra"]["muse_android"]["fidelity"] == "header"
    assert c_row["extra"]["proxy"] == "http://user:pass@host.example.test:8080"
    with pytest.raises(m.MuseTransferError):
        m.parse_cookie_header("hatch_vml=only")


def test_muse_android_api_endpoints(tmp_path, monkeypatch):
    db = _use_temp_db(tmp_path, monkeypatch)
    from backend.webui.app import app
    db.save_registered({"email": "api@example.test", "session_token": "API_TOKEN_123", "status": "activated"})
    client = TestClient(app)
    formats = {f["id"]: f for f in client.get("/api/registered/export/formats").json()["formats"]}
    assert "muse_android_encrypted" in formats and "muse_cookie_header" in formats
    cookie = client.post("/api/registered/export", json={"format": "muse_cookie_header", "emails": ["api@example.test"]})
    assert cookie.status_code == 200 and cookie.json()["text"].startswith("hatch_sess=API_TOKEN_123")
    short = client.post("/api/registered/export/muse", json={"emails": ["api@example.test"], "password": "short"})
    assert short.status_code == 400
    exported = client.post("/api/registered/export/muse", json={
        "emails": ["api@example.test"], "password": "SYNTHETIC-pass-2026",
    })
    assert exported.status_code == 200
    content = exported.json()["content"]
    assert exported.json()["count"] == 1
    bad = client.post("/api/registered/import/muse", json={"format": "bundle", "text": content, "password": "WRONG-pass-123"})
    assert bad.status_code == 400
    db.delete_registered("api@example.test")
    imported = client.post("/api/registered/import/muse", json={
        "format": "bundle", "text": content, "password": "SYNTHETIC-pass-2026", "email": "imported@example.test",
    })
    assert imported.status_code == 200
    assert imported.json()["imported"][0]["email"] == "imported@example.test"
    assert db.get_registered("imported@example.test")["session_token"] == "API_TOKEN_123"
    cookie_import = client.post("/api/registered/import/muse", json={
        "format": "cookie", "text": "hatch_sess=COOKIE_API_TOKEN", "email": "cookie-api@example.test",
    })
    assert cookie_import.status_code == 200
    assert db.get_registered("cookie-api@example.test")["session_token"] == "COOKIE_API_TOKEN"
