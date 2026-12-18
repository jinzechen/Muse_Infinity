"""TOTP 密钥生成与链接工具。

验证码由使用者部署在 Cloudflare 上的 TOTP Worker 生成，本模块只负责生成
随机 Base32 密钥、拼装 Worker 链接与 otpauth:// 链接，不在本地计算验证码。
"""
from __future__ import annotations

import base64
import re
import secrets
from urllib.parse import quote, urlencode

_BASE32_CLEAN = re.compile(r"[^A-Z2-7]")


class TOTPError(ValueError):
    """密钥、链接生成或校验失败。"""


def normalize_secret(secret: str) -> str:
    """去除非 Base32 字符并转大写；空值抛 TOTPError。"""
    value = _BASE32_CLEAN.sub("", (secret or "").upper())
    if not value:
        raise TOTPError("secret 为空或不是合法的 base32")
    return value


def generate_secret(byte_length: int = 20) -> str:
    """生成 160 位随机 Base32 密钥（32 字符，无填充）。"""
    raw = secrets.token_bytes(max(10, int(byte_length)))
    return base64.b32encode(raw).decode("ascii").rstrip("=")


def normalize_worker_url(base_url: str) -> str:
    """规范化 Cloudflare TOTP Worker 基础地址（去掉末尾斜杠）。"""
    url = (base_url or "").strip().rstrip("/")
    if not url:
        raise TOTPError("请填写 TOTP Worker 地址")
    if not re.match(r"^https?://[^\s/]+", url, re.IGNORECASE):
        raise TOTPError("TOTP Worker 地址需为 http(s):// 开头的完整 URL")
    return url


def build_totp_link(base_url: str, secret: str) -> str:
    """拼接 Cloudflare Worker 验证码链接：<base_url>/tok/<SECRET>。"""
    base = normalize_worker_url(base_url)
    value = normalize_secret(secret)
    return f"{base}/tok/{quote(value, safe='')}"


def build_otpauth_uri(
    account: str,
    secret: str,
    *,
    issuer: str = "muse.ai",
    digits: int = 6,
    period: int = 30,
) -> str:
    """生成可导入常见验证器 App 的 otpauth:// 链接。"""
    value = normalize_secret(secret)
    issuer = (issuer or "muse.ai").strip() or "muse.ai"
    label = quote(f"{issuer}:{account}", safe="@:")
    params = urlencode({
        "secret": value,
        "issuer": issuer,
        "algorithm": "SHA1",
        "digits": int(digits),
        "period": int(period),
    })
    return f"otpauth://totp/{label}?{params}"
