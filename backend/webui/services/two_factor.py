"""2FA（TOTP）配置与账号密钥分配。

验证码由使用者在 Cloudflare 上自建并已部署的 TOTP Worker 提供
（例如 https://2fa.jinzechen.fun/tok/<SECRET>）。本模块只负责：
- 读取/保存 2FA 配置（Worker 地址、注册后自动配置开关）；
- 为注册账号生成并保存本地 TOTP 密钥，拼出可打开的 2FA 链接；
- 测试 Worker 连通性。

muse 服务端目前没有公开的「给账号绑定 TOTP」接口，因此配置 2FA 仅在本工具
的注册结果中记录密钥与链接，不会修改 muse 服务端的账号安全设置。
"""
from __future__ import annotations

import json
import urllib.error
import urllib.parse
import urllib.request
from typing import Optional

from backend.core.totp import (
    TOTPError,
    build_otpauth_uri,
    build_totp_link,
    generate_secret,
    normalize_secret,
    normalize_worker_url,
)

DEFAULT_WORKER_URL = "https://2fa.jinzechen.fun"
PROBE_SECRET = "JBSWY3DPEHPK3PXP"
_TRUTHY = {"1", "true", "yes", "on"}


def _to_bool(value) -> bool:
    if isinstance(value, bool):
        return value
    return str(value).strip().lower() in _TRUTHY


def get_two_factor_config(db) -> dict:
    """读取 2FA 配置；Worker 地址缺省为用户已部署的 Cloudflare 域名。"""
    base_url = (db.get_setting("totp_worker_url", "") or "").strip() or DEFAULT_WORKER_URL
    return {
        "base_url": base_url.rstrip("/"),
        "auto_configure": _to_bool(db.get_setting("totp_auto_configure", "0")),
    }


def link_template(base_url: str) -> str:
    base = (base_url or "").strip().rstrip("/")
    return f"{base}/tok/<BASE32_SECRET>" if base else "/tok/<BASE32_SECRET>"


def save_two_factor_config(db, data: dict) -> dict:
    """校验并保存 2FA 配置，返回保存后的完整配置。"""
    current = get_two_factor_config(db)
    if data.get("base_url") is not None:
        raw = str(data["base_url"]).strip()
        if raw:
            try:
                current["base_url"] = normalize_worker_url(raw)
            except TOTPError as exc:
                raise ValueError(str(exc)) from exc
        else:
            current["base_url"] = ""
    if data.get("auto_configure") is not None:
        current["auto_configure"] = _to_bool(data["auto_configure"])

    if current["auto_configure"] and not current["base_url"]:
        raise ValueError("开启自动配置 2FA 前请先填写 TOTP Worker 地址")

    db.set_setting("totp_worker_url", current["base_url"])
    db.set_setting("totp_auto_configure", "1" if current["auto_configure"] else "0")
    return get_two_factor_config(db)


def fetch_worker_code(base_url: str, secret: str, timeout: float = 8.0) -> dict:
    """请求 Cloudflare TOTP Worker 的 JSON 结果：GET <base_url>/tok/<secret>?format=json。"""
    base = normalize_worker_url(base_url)
    url = f"{base}/tok/{urllib.parse.quote(normalize_secret(secret), safe='')}?format=json"
    request = urllib.request.Request(
        url,
        headers={"Accept": "application/json", "User-Agent": "MuseRegTool/2FA"},
    )
    try:
        with urllib.request.urlopen(request, timeout=timeout) as response:
            body = response.read(65536).decode("utf-8", errors="replace")
    except urllib.error.HTTPError as exc:
        detail = ""
        try:
            detail = exc.read(512).decode("utf-8", errors="replace")
        except Exception:
            detail = ""
        raise RuntimeError(f"TOTP Worker 返回 HTTP {exc.code}: {detail[:160]}") from exc
    except (urllib.error.URLError, TimeoutError, OSError) as exc:
        raise RuntimeError(f"无法连接 TOTP Worker: {exc}") from exc
    try:
        payload = json.loads(body)
    except ValueError as exc:
        raise RuntimeError("TOTP Worker 返回的不是 JSON，请确认地址指向已部署的 Worker") from exc
    if not isinstance(payload, dict) or not payload.get("code"):
        raise RuntimeError("TOTP Worker 响应缺少 code 字段")
    return payload


def test_two_factor(db) -> dict:
    """用固定测试密钥验证当前 Worker 地址是否可用。"""
    config = get_two_factor_config(db)
    payload = fetch_worker_code(config["base_url"], PROBE_SECRET)
    code = str(payload.get("code") or "")
    remaining = payload.get("remaining")
    suffix = f"，剩余 {remaining} 秒" if remaining is not None else ""
    return {
        "ok": True,
        "message": f"TOTP Worker 连接正常（测试码 {code}{suffix}）",
        "code": code,
        "remaining": remaining,
        "base_url": config["base_url"],
    }


def otpauth_for(email: str, secret: str) -> str:
    return build_otpauth_uri(email, secret, issuer="muse.ai", digits=6, period=30)


def account_two_factor_payload(email: str, secret: str, config: Optional[dict] = None) -> dict:
    """返回给前端的账号 2FA 信息：密钥、Worker 链接、otpauth 链接。"""
    cfg = config or {}
    base_url = cfg.get("base_url") or DEFAULT_WORKER_URL
    return {
        "email": email,
        "configured": True,
        "secret": secret,
        "link": build_totp_link(base_url, secret),
        "otpauth_uri": otpauth_for(email, secret),
        "base_url": base_url,
    }


def configure_accounts(db, emails: list[str], *, regenerate: bool = False) -> dict:
    """为指定注册账号生成/复用 TOTP 密钥并写入注册结果表。"""
    config = get_two_factor_config(db)
    if not config["base_url"]:
        raise ValueError("请先在「2FA 配置」填写 TOTP Worker 地址")
    results: dict[str, dict] = {}
    for raw in emails or []:
        email = (str(raw) or "").strip().lower()
        if not email or email in results:
            continue
        cred = db.get_registered(email)
        if not cred:
            results[email] = {"ok": False, "reason": "not_found", "label": "未找到"}
            continue
        existing = str(cred.get("totp_secret") or "").strip()
        secret = existing
        created = False
        if regenerate or not secret:
            secret = generate_secret()
            db.set_registered_two_factor(email, secret)
            created = True
        payload = account_two_factor_payload(email, secret, config)
        results[email] = {"ok": True, "created": created, **payload}
    return {"ok": True, "results": results, "config": config}


def account_two_factor(db, email: str) -> dict:
    """读取账号已保存的 2FA 密钥与链接。"""
    normalized = (email or "").strip().lower()
    cred = db.get_registered(normalized)
    if not cred:
        raise LookupError("not_found")
    secret = str(cred.get("totp_secret") or "").strip()
    if not secret:
        return {"email": normalized, "configured": False, "secret": "", "link": "",
                "otpauth_uri": "", "base_url": get_two_factor_config(db)["base_url"]}
    return account_two_factor_payload(normalized, secret, get_two_factor_config(db))
