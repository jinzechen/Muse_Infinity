"""Kongbai333/muse-android 账号迁移协议（.muse-account 加密账号包 / Cookie 文本）互操作。

加密账号包格式与 Muse Android 的 AccountTransferCrypto / AccountTransferBundle 保持一致：
- 外层：{"format":"muse-account-transfer","version":1,"kdf":"PBKDF2-HMAC-SHA256","iterations":600000,
         "salt":"<b64 16B>","cipher":"AES-256-GCM","nonce":"<b64 12B>","ciphertext":"<b64>"}
- AAD：muse-account-transfer:v1:PBKDF2-HMAC-SHA256:600000:AES-256-GCM
- 内层：{"format":"muse-account-payload","version":1,"accounts":[...],"proxies":[...]}
"""
from __future__ import annotations

import base64
import json
import os
import re
import time
from typing import Optional
from urllib.parse import quote, unquote, urlsplit

from cryptography.exceptions import InvalidTag
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
from cryptography.hazmat.primitives.kdf.pbkdf2 import PBKDF2HMAC

OUTER_FORMAT = "muse-account-transfer"
PAYLOAD_FORMAT = "muse-account-payload"
VERSION = 1
KDF_NAME = "PBKDF2-HMAC-SHA256"
CIPHER_NAME = "AES-256-GCM"
ITERATIONS = 600000
AAD = b"muse-account-transfer:v1:PBKDF2-HMAC-SHA256:600000:AES-256-GCM"
THEME_ITERATIONS = ITERATIONS
MAX_PLAINTEXT_BYTES = 4 * 1024 * 1024
MAX_FILE_BYTES = 6 * 1024 * 1024
MAX_ACCOUNTS = 32
MAX_PROXIES = 32
MAX_COOKIES = 256
MAX_PASSWORD_BYTES = 1024
CONFIG_ROUNDS = 600000

MUSE_URL = "https://muse.ai/"
ALLOWED_DOMAINS = {"muse.ai", ".muse.ai", "www.muse.ai", ".www.muse.ai"}
COOKIE_NAME_RE = re.compile(r"[!#$%&'*+.^_`|~0-9A-Za-z-]{1,256}")
EMAIL_RE = re.compile(r"^[^@\s]+@[^@\s]+\.[^@\s]+$")


class MuseTransferError(ValueError):
    """errors carry a machine-readable code in .code (format/password/authentication/...)."""

    def __init__(self, code: str, message: str):
        super().__init__(message)
        self.code = code


def _fmt_b64(raw: bytes) -> str:
    return base64.b64encode(raw).decode("ascii")


def _parse_b64(text: str) -> bytes:
    if not isinstance(text, str):
        raise MuseTransferError("format", "账号包字段类型无效")
    try:
        raw = base64.b64decode(text, validate=True)
    except Exception as exc:
        raise MuseTransferError("format", f"账号包 Base64 无效: {exc}") from exc
    return raw


def validate_password(password: str) -> bytes:
    if password is None:
        raise MuseTransferError("password", "需要填写迁移密码（至少 8 个字节）")
    if not isinstance(password, str):
        raise MuseTransferError("password", "密码格式无效")
    try:
        raw = password.encode("utf-8")
    except UnicodeEncodeError as exc:
        raise MuseTransferError("password", "密码包含无效字符") from exc
    if len(raw) < 8 or len(raw) > MAX_PASSWORD_BYTES:
        raise MuseTransferError("password", "迁移密码长度需为 8–1024 个 UTF-8 字节（建议 8 位以上）")
    return raw


def _derive_key(password: str, salt: bytes) -> bytes:
    kdf = PBKDF2HMAC(algorithm=hashes.SHA256(), length=32, salt=salt, iterations=ITERATIONS)
    return kdf.derive(validate_password(password))


def encrypt_payload(payload: dict, password: str) -> str:
    """将 payload 序列化并加密成 .muse-account 外层 JSON 文本。"""
    plain = json.dumps(payload, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    if not plain or len(plain) > MAX_PLAINTEXT_BYTES:
        raise MuseTransferError("payload", "账号包明文为空或超过 4MB 上限")
    salt = os.urandom(16)
    nonce = os.urandom(12)
    key = _derive_key(password, salt)
    encrypted = AESGCM(key).encrypt(nonce, plain, AAD)
    envelope = (
        '{"format":"' + OUTER_FORMAT + '","version":' + str(VERSION)
        + ',"kdf":"' + KDF_NAME + '","iterations":' + str(ITERATIONS)
        + ',"salt":"' + _fmt_b64(salt) + '","cipher":"' + CIPHER_NAME
        + '","nonce":"' + _fmt_b64(nonce) + '","ciphertext":"' + _fmt_b64(encrypted) + '"}'
    )
    if len(envelope) > MAX_FILE_BYTES:
        raise MuseTransferError("payload", "账号包超过 6MB 上限")
    return envelope


def decrypt_text(text: str, password: str) -> bytes:
    """解密 .muse-account 文本，返回内层 payload 字节。"""
    if text is None:
        raise MuseTransferError("format", "账号包内容为空")
    if isinstance(text, bytes):
        text = text.decode("ascii", errors="replace")
    raw_file = text.strip()
    if not raw_file:
        raise MuseTransferError("format", "账号包内容为空")
    if len(raw_file.encode("utf-8")) > MAX_FILE_BYTES:
        raise MuseTransferError("format", "账号包超过 6MB 上限")
    try:
        envelope = json.loads(raw_file)
    except ValueError as exc:
        raise MuseTransferError("format", "账号包不是合法 JSON（应为 .muse-account 文件内容）") from exc
    if not isinstance(envelope, dict):
        raise MuseTransferError("format", "账号包外层格式无效")
    if envelope.get("format") != OUTER_FORMAT or envelope.get("version") != VERSION:
        raise MuseTransferError("format", "账号包格式或版本不受支持（需要 muse-account-transfer v1）")
    if envelope.get("kdf") != KDF_NAME or envelope.get("iterations") != ITERATIONS:
        raise MuseTransferError("format", "账号包 KDF/迭代参数不受支持")
    if envelope.get("cipher") != CIPHER_NAME:
        raise MuseTransferError("format", "账号包加密算法不受支持")
    salt = _parse_b64(envelope.get("salt"))
    nonce = _parse_b64(envelope.get("nonce"))
    ciphertext = _parse_b64(envelope.get("ciphertext"))
    if len(salt) != 16 or len(nonce) != 12:
        raise MuseTransferError("format", "账号包 salt/nonce 长度无效")
    if len(ciphertext) < 17 or len(ciphertext) > MAX_PLAINTEXT_BYTES + 16:
        raise MuseTransferError("format", "账号包密文长度无效")
    key = _derive_key(password, salt)
    try:
        plain = AESGCM(key).decrypt(nonce, ciphertext, AAD)
    except InvalidTag as exc:
        raise MuseTransferError("authentication", "密码错误或账号包已损坏") from exc
    except Exception as exc:
        raise MuseTransferError("authentication", "解密失败：密码错误或账号包已损坏") from exc
    return plain


def decrypt_bundle(text: str, password: str) -> dict:
    plain = decrypt_text(text, password)
    try:
        payload = json.loads(plain.decode("utf-8"))
    except Exception as exc:
        raise MuseTransferError("format", "账号包明文不是合法 UTF-8 JSON") from exc
    validate_payload(payload)
    return payload


# ──────────────────────────── payload 校验 ────────────────────────────


def _as_dict(value, what: str) -> dict:
    if not isinstance(value, dict):
        raise MuseTransferError("format", f"{what} 格式无效")
    return value


def _as_list(value, what: str, minimum: int, maximum: int) -> list:
    if not isinstance(value, list) or not (minimum <= len(value) <= maximum):
        raise MuseTransferError("format", f"{what} 数量无效")
    return value


def _text(value, what: str, minimum: int = 0, maximum: int = 4096) -> str:
    if not isinstance(value, str):
        raise MuseTransferError("format", f"{what} 类型无效")
    if len(value.encode("utf-8")) < minimum or len(value.encode("utf-8")) > maximum:
        raise MuseTransferError("format", f"{what} 长度无效")
    return value


def _nullable_bool(value, what: str) -> Optional[bool]:
    if value is not None and not isinstance(value, bool):
        raise MuseTransferError("format", f"{what} 类型无效")
    return value


def _trusted_url(url: str) -> str:
    parts = urlsplit(url or "")
    if (parts.scheme != "https" or parts.hostname not in ("muse.ai", "www.muse.ai")
            or parts.username is not None or parts.password is not None
            or (parts.port is not None and parts.port != 443) or len(url) > 2048):
        raise MuseTransferError("format", "Cookie 来源 URL 必须是 https://muse.ai 或 https://www.muse.ai")
    return url


def validate_payload(payload) -> dict:
    """按 Muse Android AccountTransferBundle.parse 的字段约束校验内层 payload。"""
    root = _as_dict(payload, "账号包内容")
    if set(root.keys()) != {"format", "version", "accounts", "proxies"}:
        raise MuseTransferError("format", "账号包顶层字段不符合 muse-account-payload v1")
    if root.get("format") != PAYLOAD_FORMAT or root.get("version") != VERSION:
        raise MuseTransferError("format", "账号包 payload 格式/版本不受支持")
    raw_proxies = _as_list(root.get("proxies"), "proxies", 0, MAX_PROXIES)
    raw_accounts = _as_list(root.get("accounts"), "accounts", 1, MAX_ACCOUNTS)
    proxy_refs = set()
    used_proxies = set()
    for item in raw_proxies:
        proxy = _as_dict(item, "proxy")
        if set(proxy.keys()) != {"proxy_ref", "name", "protocol", "host", "port", "auth"}:
            raise MuseTransferError("format", "代理字段不符合协议")
        ref = _text(proxy["proxy_ref"], "proxy_ref", 1, 64)
        if not re.fullmatch(r"[A-Za-z0-9_-]{1,64}", ref) or ref in proxy_refs:
            raise MuseTransferError("format", "proxy_ref 无效或重复")
        proxy_refs.add(ref)
        _text(proxy["name"], "proxy.name", 1, 512)
        if proxy["protocol"] not in ("http", "https", "socks5"):
            raise MuseTransferError("format", "代理协议仅支持 http/https/socks5")
        if not isinstance(proxy["port"], int) or isinstance(proxy["port"], bool) or not (1 <= proxy["port"] <= 65535):
            raise MuseTransferError("format", "代理端口无效")
        _text(proxy["host"], "proxy.host", 1, 280)
        if proxy["auth"] is not None:
            auth = _as_dict(proxy["auth"], "proxy.auth")
            if set(auth.keys()) != {"username", "password"}:
                raise MuseTransferError("format", "代理认证字段无效")
            _text(auth["username"], "proxy.username", 1, 1024)
            _text(auth["password"], "proxy.password", 0, 4096)
    account_refs = set()
    for item in raw_accounts:
        account = _as_dict(item, "account")
        if set(account.keys()) != {"account_ref", "name", "network", "cookies"}:
            raise MuseTransferError("format", "账号字段不符合协议")
        ref = _text(account["account_ref"], "account_ref", 1, 64)
        if not re.fullmatch(r"[A-Za-z0-9_-]{1,64}", ref) or ref in account_refs:
            raise MuseTransferError("format", "account_ref 无效或重复")
        account_refs.add(ref)
        name = _text(account["name"], "account.name", 1, 512)
        if len(name) > 128 or not name.strip():
            raise MuseTransferError("format", "账号名称无效")
        network = _as_dict(account["network"], "network")
        if set(network.keys()) != {"mode", "proxy_ref", "bypass_policy", "source_force_proxy"}:
            raise MuseTransferError("format", "账号网络字段无效")
        mode = network["mode"]
        if mode == "proxy":
            pref = network["proxy_ref"]
            if not isinstance(pref, str) or pref not in proxy_refs or network["bypass_policy"] not in ("strict", "platform"):
                raise MuseTransferError("format", "账号代理引用无效")
            used_proxies.add(pref)
        elif mode == "system":
            if network["proxy_ref"] is not None or network["bypass_policy"] != "platform" or network["source_force_proxy"] is not None:
                raise MuseTransferError("format", "系统网络字段无效")
        else:
            raise MuseTransferError("format", "账号网络模式无效")
        cookie_data = _as_dict(account["cookies"], "cookies")
        if set(cookie_data.keys()) != {"fidelity", "coverage_urls", "items"}:
            raise MuseTransferError("format", "Cookie 字段无效")
        if cookie_data["fidelity"] not in ("attributes", "header"):
            raise MuseTransferError("format", "Cookie 保真级别无效")
        coverage = _as_list(cookie_data["coverage_urls"], "coverage_urls", 1, 16)
        checked = []
        for url in coverage:
            trusted = _trusted_url(_text(url, "coverage_url", 1, 2048))
            if trusted in checked:
                raise MuseTransferError("format", "coverage_urls 重复")
            checked.append(trusted)
        items = _as_list(cookie_data["items"], "cookies.items", 1, MAX_COOKIES)
        has_hatch = False
        for raw_cookie in items:
            c = _as_dict(raw_cookie, "cookie")
            if set(c.keys()) != {
                "source_url", "name", "value", "domain", "path", "expires_at_unix_seconds",
                "secure", "http_only", "same_site", "session", "host_only",
            }:
                raise MuseTransferError("format", "Cookie 项字段不符合协议")
            source_url = _trusted_url(_text(c["source_url"], "cookie.source_url", 1, 2048))
            if source_url not in coverage:
                raise MuseTransferError("format", "Cookie 来源 URL 不在 coverage_urls 内")
            cookie_name = _text(c["name"], "cookie.name", 1, 256)
            if not COOKIE_NAME_RE.fullmatch(cookie_name):
                raise MuseTransferError("format", "Cookie 名称无效")
            cookie_value = _text(c["value"], "cookie.value", 0, 16384)
            if ";" in cookie_value:
                raise MuseTransferError("format", "Cookie 值包含非法分号")
            domain = c["domain"]
            if domain is not None:
                if domain not in ALLOWED_DOMAINS:
                    raise MuseTransferError("format", "Cookie 域名必须是 muse.ai")
            host_only = _nullable_bool(c["host_only"], "cookie.host_only")
            if domain is None and host_only is False:
                raise MuseTransferError("format", "Cookie 域名属性无效")
            path = c["path"]
            if path is not None and (not isinstance(path, str) or not path.startswith("/") or ";" in path):
                raise MuseTransferError("format", "Cookie path 无效")
            _nullable_bool(c["secure"], "cookie.secure")
            _nullable_bool(c["http_only"], "cookie.http_only")
            same = c["same_site"]
            if same is not None and same not in ("unspecified", "lax", "strict", "none"):
                raise MuseTransferError("format", "Cookie same_site 无效")
            if same == "none" and c["secure"] is False:
                raise MuseTransferError("format", "Cookie SameSite=None 需要 Secure")
            session = _nullable_bool(c["session"], "cookie.session")
            expires = c["expires_at_unix_seconds"]
            if expires is not None:
                if not isinstance(expires, int) or isinstance(expires, bool) or not (1 <= expires <= 253402300799):
                    raise MuseTransferError("format", "Cookie 过期时间无效")
            if (session is True and expires is not None) or (session is False and expires is None):
                raise MuseTransferError("format", "Cookie session/expires 不一致")
            if cookie_name == "hatch_sess" and cookie_value:
                has_hatch = True
        if not has_hatch:
            raise MuseTransferError("format", "账号缺少有效的 hatch_sess Cookie")
    if used_proxies != proxy_refs:
        raise MuseTransferError("format", "存在未被账号引用的代理")
    return root


# ──────────────────────────── 代理解析/格式化 ────────────────────────────


def parse_proxy_line(line: str) -> Optional[dict]:
    """解析 Infinity 支持的代理格式，返回 {protocol,host,port,username,password}。"""
    text = (line or "").strip()
    if not text:
        return None
    protocol, host, port, username, password = "http", "", 0, "", ""
    if re.match(r"^[a-z][a-z0-9+.-]*://", text, re.I):
        parts = urlsplit(text)
        scheme = parts.scheme.lower()
        if scheme in ("socks5h", "socks5"):
            protocol = "socks5"
        elif scheme in ("http", "https"):
            protocol = scheme
        else:
            raise MuseTransferError("format", f"不支持将 {scheme} 代理写入 Muse 账号包（仅支持 http/https/socks5）")
        if not parts.hostname or not parts.port:
            raise MuseTransferError("format", "代理地址缺少主机名或端口")
        host, port = parts.hostname, int(parts.port)
        if parts.username is not None:
            username = unquote(parts.username)
            password = unquote(parts.password or "")
    else:
        last = text
        if last.startswith("["):
            raise MuseTransferError("format", "暂不支持方括号 IPv6 四段代理格式，请改用 URL 格式")
        chunks = text.split(":")
        if len(chunks) == 2:
            host, port = chunks[0], int(chunks[1])
        elif len(chunks) == 4:
            host, port, username, password = chunks[0], int(chunks[1]), chunks[2], chunks[3]
        else:
            raise MuseTransferError("format", "无法解析代理格式（支持 http://、socks5://、host:port、host:port:user:pass）")
    if not host or not (1 <= port <= 65535):
        raise MuseTransferError("format", "代理主机或端口无效")
    return {"protocol": protocol, "host": host, "port": int(port),
            "username": username, "password": password}


def format_proxy(proxy: Optional[dict]) -> str:
    if not proxy:
        return ""
    auth = ""
    if proxy.get("auth"):
        auth = f'{quote(str(proxy["auth"].get("username") or ""), safe="")}:{quote(str(proxy["auth"].get("password") or ""), safe="")}@'
    return f'{proxy["protocol"]}://{auth}{proxy["host"]}:{proxy["port"]}'


# ──────────────────────────── 注册结果 → Muse 账号包 ────────────────────────────


def _cookies_from_row(row: dict) -> list[dict]:
    existing = ((row.get("extra") or {}).get("muse_android") or {}).get("cookies")
    if isinstance(existing, list) and existing:
        try:
            items = []
            for c in existing:
                if isinstance(c, dict) and c.get("name") and "value" in c:
                    items.append({
                        "source_url": c.get("source_url") or MUSE_URL,
                        "name": str(c["name"]),
                        "value": str(c["value"]),
                        "domain": c.get("domain", "muse.ai"),
                        "path": c.get("path", "/"),
                        "expires_at_unix_seconds": c.get("expires_at_unix_seconds"),
                        "secure": c.get("secure", True),
                        "http_only": c.get("http_only", True),
                        "same_site": c.get("same_site", "unspecified"),
                        "session": c.get("session", c.get("expires_at_unix_seconds") is None),
                        "host_only": c.get("host_only", True),
                    })
            if any(c["name"] == "hatch_sess" and c["value"] for c in items):
                return items
        except Exception:
            pass
    header = str(row.get("cookie_header") or "").strip()
    cookies: list[dict] = []
    seen = set()
    if header:
        if header.lower().startswith("cookie:"):
            header = header[7:].strip()
        for pair in header.split(";"):
            pair = pair.strip()
            if not pair or "=" not in pair:
                continue
            name, value = pair.split("=", 1)
            name, value = name.strip(), value.strip()
            if not name or name in seen or not COOKIE_NAME_RE.fullmatch(name) or ";" in value:
                continue
            seen.add(name)
            cookies.append(_base_cookie(name, value))
    token = str(row.get("session_token") or "").strip()
    if token and "hatch_sess" not in seen:
        cookies.insert(0, _base_cookie("hatch_sess", token))
    return cookies


def _base_cookie(name: str, value: str) -> dict:
    return {
        "source_url": MUSE_URL,
        "name": name,
        "value": value,
        "domain": "muse.ai",
        "path": "/",
        "expires_at_unix_seconds": None,
        "secure": True,
        "http_only": True,
        "same_site": "unspecified",
        "session": True,
        "host_only": True,
    }


def build_payload(rows: list[dict], *, proxy: str = "") -> tuple[dict, list[str]]:
    cleaned = [r for r in rows or [] if r and r.get("email")]
    if not cleaned:
        raise MuseTransferError("payload", "没有可导出的账号")
    if len(cleaned) > MAX_ACCOUNTS:
        raise MuseTransferError("payload", f"Muse 安卓单个账号包最多 {MAX_ACCOUNTS} 个账号，请分批导出")
    proxy_info = parse_proxy_line(proxy) if (proxy or "").strip() else None
    proxies: list[dict] = []
    proxy_ref = None
    if proxy_info:
        proxy_ref = "proxy-1"
        proxies.append({
            "proxy_ref": proxy_ref,
            "name": "Infinity 静态代理",
            "protocol": proxy_info["protocol"],
            "host": proxy_info["host"],
            "port": proxy_info["port"],
            "auth": ({"username": proxy_info["username"], "password": proxy_info["password"]}
                     if proxy_info["username"] else None),
        })
    accounts = []
    skipped: list[str] = []
    index = 0
    for row in cleaned:
        cookies = _cookies_from_row(row)
        if not any(c["name"] == "hatch_sess" and c["value"] for c in cookies):
            skipped.append(str(row.get("email")))
            continue
        index += 1
        name = str(((row.get("extra") or {}).get("muse_android") or {}).get("name") or row.get("email"))
        name = name[:128] if name.strip() else str(row.get("email"))
        accounts.append({
            "account_ref": f"account-{index}",
            "name": name,
            "network": {
                "mode": "proxy" if proxy_ref else "system",
                "proxy_ref": proxy_ref,
                "bypass_policy": "strict" if proxy_ref else "platform",
                "source_force_proxy": None,
            },
            "cookies": {
                "fidelity": "attributes",
                "coverage_urls": [MUSE_URL],
                "items": cookies[:MAX_COOKIES],
            },
        })
    if not accounts:
        raise MuseTransferError("payload", "选中的账号都没有可迁移的 hatch_sess 会话，无法导出")
    payload = {"format": PAYLOAD_FORMAT, "version": VERSION, "accounts": accounts, "proxies": proxies}
    validate_payload(payload)
    return payload, skipped


def export_rows_to_bundle(rows: list[dict], *, password: str, proxy: str = "") -> dict:
    validate_password(password)
    payload, skipped = build_payload(rows, proxy=proxy)
    content = encrypt_payload(payload, password)
    return {
        "ok": True,
        "filename": "Muse-Accounts.muse-account",
        "mime": "application/octet-stream",
        "content": content,
        "count": len(payload["accounts"]),
        "skipped": skipped,
        "emails": [row.get("email") for row in rows if row.get("email") and row.get("email") not in skipped][:MAX_ACCOUNTS],
    }


# ──────────────────────────── Muse 账号包 / Cookie → 注册结果 ────────────────────────────


def _derive_email(db, name: str, hatch_sess: str, fallback_email: str, used: set[str], counter: int) -> str:
    candidate = (fallback_email or "").strip().lower()
    if candidate and EMAIL_RE.match(candidate) and candidate not in used:
        return candidate
    candidate = (name or "").strip().lower()
    if EMAIL_RE.match(candidate) and candidate not in used:
        return candidate
    try:
        found = db.find_registered_email_by_session(hatch_sess)
    except Exception:
        found = ""
    if found and found not in used:
        return found.lower()
    local = re.sub(r"[^a-z0-9._-]", "", candidate)[:40].strip(".-_") or f"muse{counter}"
    base = f"{local}@imported.local"
    email = base
    n = 1
    while email in used:
        n += 1
        email = f"{local}-{n}@imported.local"
    return email


def _import_account(db, account: dict, proxies: dict[str, dict], *, fallback_email: str,
                    used: set[str], counter: int) -> dict:
    cookies = account["cookies"]["items"]
    hatch = next((c["value"] for c in cookies if c["name"] == "hatch_sess" and c.get("value")), "")
    if not hatch:
        raise MuseTransferError("format", "账号缺少 hatch_sess Cookie")
    account_name = str(account.get("name") or "")
    email = _derive_email(db, account_name, hatch, fallback_email, used, counter)
    network = account.get("network") or {}
    proxy_obj = proxies.get(network.get("proxy_ref")) if network.get("mode") == "proxy" else None
    proxy_line = format_proxy(proxy_obj)
    cookie_header = "; ".join(f'{c["name"]}={c["value"]}' for c in cookies if c.get("name"))
    record = {
        "email": email,
        "session_token": hatch,
        "cookie_header": cookie_header or f"hatch_sess={hatch}",
        "status": "activated",
        "stage": "muse_import",
        # save_registered 把非直接列字段合并进 extra_json，因此这里平铺传入。
        "muse_name": account_name,
        "muse_android": {
            "account_ref": account.get("account_ref") or "",
            "name": account_name,
            "network": network,
            "proxy": proxy_line,
            "cookies": cookies,
            "fidelity": account["cookies"].get("fidelity") or "attributes",
            "coverage_urls": account["cookies"].get("coverage_urls") or [MUSE_URL],
        },
        "source": "muse_android",
        "proxy": proxy_line,
    }
    db.save_registered(record)
    return {
        "email": email,
        "name": account_name,
        "proxy": proxy_line,
        "cookies": len(cookies),
        "has_hatch_sess": True,
    }


def import_bundle(db, text: str, password: str, *, fallback_email: str = "") -> dict:
    validate_password(password)
    payload = decrypt_bundle(text, password)
    proxies = {p["proxy_ref"]: p for p in payload["proxies"]}
    used: set[str] = set()
    imported: list[dict] = []
    errors: list[dict] = []
    for index, account in enumerate(payload["accounts"], start=1):
        try:
            row = _import_account(
                db, account, proxies,
                fallback_email=fallback_email if len(payload["accounts"]) == 1 else "",
                used=used, counter=index,
            )
            used.add(row["email"])
            imported.append(row)
        except Exception as exc:
            errors.append({"index": index, "name": account.get("name") or "", "error": str(exc)[:200]})
    return {
        "ok": True,
        "format": "bundle",
        "count": len(imported),
        "imported": imported,
        "errors": errors,
        "proxies": [format_proxy(p) for p in payload["proxies"]],
    }


def parse_cookie_header(raw: str) -> list[dict]:
    if raw is None:
        raise MuseTransferError("format", "Cookie 文本为空")
    if "\r" in raw or "\n" in raw.strip():
        raise MuseTransferError("format", "Cookie 文本应为单账号单行请求头（不能包含换行）")
    text = raw.strip()
    if text.lower().startswith("cookie:"):
        text = text[7:].strip()
    cookies = []
    seen = set()
    for pair in text.split(";"):
        pair = pair.strip()
        if not pair:
            continue
        if "=" not in pair:
            raise MuseTransferError("format", "Cookie 项缺少 = 号")
        name, value = pair.split("=", 1)
        name, value = name.strip(), value.strip()
        if not name or not COOKIE_NAME_RE.fullmatch(name):
            raise MuseTransferError("format", f"Cookie 名称无效: {name[:40]}")
        if name in seen:
            raise MuseTransferError("format", f"Cookie 名称重复: {name}")
        if ";" in value or len(value) > 16384:
            raise MuseTransferError("format", f"Cookie 值无效: {name}")
        seen.add(name)
        cookies.append(_base_cookie(name, value))
    if not cookies:
        raise MuseTransferError("format", "没有解析到 Cookie")
    if not any(c["name"] == "hatch_sess" and c["value"] for c in cookies):
        raise MuseTransferError("format", "Cookie 文本缺少 hatch_sess（Muse 登录会话）")
    return cookies[:MAX_COOKIES]


def import_cookie_text(db, text: str, *, name: str = "", email: str = "", proxy: str = "") -> dict:
    cookies = parse_cookie_header(text)
    proxy_info = parse_proxy_line(proxy) if (proxy or "").strip() else None
    account = {
        "account_ref": "account-1",
        "name": (name or email or "Muse 导入账号").strip()[:128],
        "network": {"mode": "proxy" if proxy_info else "system",
                    "proxy_ref": "proxy-1" if proxy_info else None,
                    "bypass_policy": "strict" if proxy_info else "platform",
                    "source_force_proxy": None},
        "cookies": {"fidelity": "header", "coverage_urls": [MUSE_URL], "items": cookies},
    }
    proxies = {}
    if proxy_info:
        proxies["proxy-1"] = {"protocol": proxy_info["protocol"], "host": proxy_info["host"],
                              "port": proxy_info["port"],
                              "auth": ({"username": proxy_info["username"], "password": proxy_info["password"]}
                                       if proxy_info["username"] else None)}
    used: set[str] = set()
    row = _import_account(db, account, proxies, fallback_email=email, used=used, counter=1)
    return {
        "ok": True, "format": "cookie", "count": 1, "imported": [row], "errors": [],
        "proxies": [format_proxy(p) for p in proxies.values()] if proxy_info else [],
    }
