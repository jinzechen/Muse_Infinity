"""Domain HTTP endpoints with original paths and response contracts."""
from __future__ import annotations
from fastapi import APIRouter
import base64
import time
from fastapi import HTTPException, Query
from backend.registration.flow import check_account_live, redeem_registered_account
from backend.webui import db, export_formats
from backend.webui.schemas import (
    BulkDeleteRegisteredReq, CheckLiveReq, ConfigureTwoFactorReq, ExportRegisteredReq, RedeemAccountReq,
    SaveBoundTwoFactorReq,
    MuseExportReq,
    MuseImportReq,
)
from backend.webui.services import registered as service
from backend.webui.services import two_factor as two_factor_service
from backend.webui.services import muse_android as muse_android_service
from backend.webui.services.muse_android import MuseTransferError
from backend.core.totp import normalize_secret, TOTPError
import logging
logger = logging.getLogger("webui")

router = APIRouter()


@router.get("/api/registered")
def api_registered(
    limit: int = Query(20, ge=1, le=1000), offset: int = Query(0, ge=0),
    filter: str = "all",
):
    items = db.list_registered(limit=limit, offset=offset, filter_rt=filter)
    total = db.count_registered(filter_rt=filter)
    return {
        "ok": True,
        "items": items,
        "total": total,
        "summary": db.registered_stats(),
    }


@router.get("/api/registered/export/formats")
def api_export_formats():
    return {"ok": True, "formats": export_formats.list_formats()}


@router.post("/api/registered/export")
def api_export_registered(req: ExportRegisteredReq):
    fmt = export_formats.get_format(req.format)
    if fmt is None:
        raise HTTPException(400, f"未知导出格式: {req.format}")
    if fmt.id == "muse_android_encrypted":
        raise HTTPException(400, "Muse 安卓加密账号包需要设置迁移密码，请使用 /api/registered/export/muse")

    if req.all:
        rows = db.list_registered_full(limit=100000)
    elif req.emails:
        rows = db.list_registered_by_emails(req.emails)
    else:
        raise HTTPException(400, "需要 emails 或 all=true")

    return service.export_response(rows, fmt, export_formats=export_formats)


@router.post("/api/registered/check_live")
def api_check_live(req: CheckLiveReq):
    """用已存 hatch_sess 请求 GET /api/hatch/invite 检测 Muse 账号存活与权限，并可同步提取自有邀请码。"""
    if not req.emails:
        raise HTTPException(400, "emails 不能为空")

    return service.check_live(req, db=db, check_account_live=check_account_live, logger=logger)


@router.post("/api/registered/redeem")
def api_redeem_registered(req: RedeemAccountReq):
    """对已注册但尚未兑换邀请码的账号执行 wake_vm + redeem + scratch_code。"""
    if not req.emails:
        raise HTTPException(400, "emails 不能为空")
    mode = (req.redeem_mode or "pool").strip().lower()
    fixed_code = (req.invite_code or "").strip()
    if mode == "single" and not fixed_code:
        raise HTTPException(400, "指定兑换模式下请填写邀请码")

    return service.redeem(req, mode=mode, fixed_code=fixed_code, db=db,
                          redeem_registered_account=redeem_registered_account)


@router.post("/api/registered/2fa")
def api_configure_two_factor(req: ConfigureTwoFactorReq):
    """为注册账号生成/复用本地 TOTP 密钥并返回 Cloudflare TOTP Worker 链接。"""
    if not req.emails:
        raise HTTPException(400, "emails 不能为空")
    try:
        return two_factor_service.configure_accounts(db, req.emails, regenerate=req.regenerate)
    except ValueError as e:
        raise HTTPException(400, str(e))


@router.get("/api/registered/{email}/2fa")
def api_registered_two_factor(email: str):
    try:
        payload = two_factor_service.account_two_factor(db, email)
    except LookupError:
        raise HTTPException(404, "not found")
    return {"ok": True, **payload}


@router.post("/api/registered/{email}/2fa/secret")
def api_save_bound_two_factor(email: str, req: SaveBoundTwoFactorReq):
    """保存 WebView 同源接口从 Muse 真实绑定流程拿到的 TOTP 密钥。"""
    normalized_email = (email or "").strip().lower()
    if not db.get_registered(normalized_email):
        raise HTTPException(404, "not found")
    try:
        secret = normalize_secret(req.secret)
    except TOTPError as exc:
        raise HTTPException(400, f"TOTP 密钥格式无效: {exc}")
    db.set_registered_two_factor(normalized_email, secret, (req.factor_id or "muse").strip() or "muse")
    payload = two_factor_service.account_two_factor(db, normalized_email)
    return {"ok": True, "bound": True, **payload}


@router.post("/api/registered/export/muse")
def api_export_muse_android(req: MuseExportReq):
    """导出 Muse Android（.muse-account）加密账号包，选中项或全部账号。"""
    if req.all:
        rows = db.list_registered_full(limit=100000)
    elif req.emails:
        rows = db.list_registered_by_emails(req.emails)
    else:
        raise HTTPException(400, "需要 emails 或 all=true")
    try:
        return muse_android_service.export_rows_to_bundle(rows, password=req.password, proxy=req.proxy)
    except MuseTransferError as exc:
        raise HTTPException(400, str(exc))


@router.post("/api/registered/import/muse")
def api_import_muse_android(req: MuseImportReq):
    """导入 Muse Android 的 .muse-account 加密账号包或单账号 Cookie 请求头文本。"""
    try:
        if req.format == "cookie":
            result = muse_android_service.import_cookie_text(
                db, req.text, name=req.name, email=req.email, proxy=req.proxy)
        else:
            result = muse_android_service.import_bundle(
                db, req.text, req.password, fallback_email=req.email)
    except MuseTransferError as exc:
        raise HTTPException(400, str(exc))
    return result


@router.get("/api/registered/{email}")
def api_registered_one(email: str):
    row = db.get_registered(email)
    if not row:
        raise HTTPException(404, "not found")
    return {"ok": True, "data": row}


@router.delete("/api/registered/{email}")
def api_delete_registered(email: str):
    if not db.delete_registered(email):
        raise HTTPException(404, "not found")
    return {"ok": True}


@router.post("/api/registered/bulk_delete")
def api_bulk_delete_registered(req: BulkDeleteRegisteredReq):
    if req.all:
        n = db.delete_all_registered()
        return {"ok": True, "deleted": n, "by": "all"}
    if req.emails:
        n = db.delete_registered_by_emails(req.emails)
        return {"ok": True, "deleted": n, "by": "emails"}
    raise HTTPException(400, "需要 emails 或 all=true")
