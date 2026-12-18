"""内置 TOTP（2FA）计算接口。

对齐 2fa.live / 之前给出的 Cloudflare Worker 方案二：

    GET /tok/<BASE32_SECRET>        -> {"code":"123456","remaining":25,"period":30,"digits":6}
    GET /api/totp/<BASE32_SECRET>   -> 同上（/api 前缀别名）

可选查询参数：digits（默认 6）、period（默认 30）。

纯标准库实现（RFC 6238），不依赖外部服务，也不联网。
"""
from __future__ import annotations

import base64
import hashlib
import hmac
import re
import struct
import time
from typing import Optional

from fastapi import APIRouter, HTTPException, Query
from fastapi.responses import JSONResponse

router = APIRouter()


def totp_code(secret: str, digits: int = 6, period: int = 30, at: Optional[float] = None) -> str:
    """按 RFC 6238 计算 TOTP 6 位码（HMAC-SHA1）。"""
    s = re.sub(r"[^A-Z2-7]", "", (secret or "").upper())
    if not s:
        raise ValueError("secret 为空或不是合法的 base32")
    pad = "=" * ((8 - len(s) % 8) % 8)
    try:
        key = base64.b32decode(s + pad, casefold=True)
    except Exception as exc:
        raise ValueError(f"secret 不是合法的 base32: {exc}")
    counter = int((time.time() if at is None else at) // period)
    msg = struct.pack(">Q", counter)
    digest = hmac.new(key, msg, hashlib.sha1).digest()
    offset = digest[-1] & 0x0F
    code = (struct.unpack(">I", digest[offset:offset + 4])[0] & 0x7FFFFFFF) % (10 ** digits)
    return f"{code:0{digits}d}"


def _totp_response(secret: str, digits: int, period: int) -> JSONResponse:
    if digits < 6 or digits > 10:
        raise HTTPException(400, "digits 需在 6-10 之间")
    if period <= 0:
        raise HTTPException(400, "period 必须大于 0")
    try:
        code = totp_code(secret, digits=digits, period=period)
    except ValueError as exc:
        raise HTTPException(400, str(exc))
    now = int(time.time())
    remaining = period - (now % period)
    return JSONResponse(
        {"code": code, "remaining": remaining, "period": period, "digits": digits},
        headers={"access-control-allow-origin": "*", "cache-control": "no-store"},
    )


@router.get("/tok/{secret}")
def api_tok(secret: str, digits: int = Query(6), period: int = Query(30)):
    """2fa.live 风格：GET /tok/<secret> 返回当前 6 位码。"""
    return _totp_response(secret, digits, period)


@router.get("/api/totp/{secret}")
def api_totp(secret: str, digits: int = Query(6), period: int = Query(30)):
    """同一实现的 /api 前缀别名。"""
    return _totp_response(secret, digits, period)
