"""失败邮箱列表与批量重试接口。"""
from __future__ import annotations

from fastapi import APIRouter, HTTPException, Query

from backend.webui import db
from backend.webui.failed_retry import CONTROLLER as RETRY
from backend.webui.schemas import RetryFailedReq

router = APIRouter()


@router.get("/api/failed-emails")
def api_failed_emails(
    limit: int = Query(100, ge=1, le=500),
    offset: int = Query(0, ge=0),
    search: str = Query("", max_length=200),
):
    items = db.list_failed_emails(limit=limit, offset=offset, search=search)
    return {
        "ok": True,
        "items": items,
        "total": db.count_failed_emails(search=search),
        "summary": db.failed_emails_summary(),
    }


@router.post("/api/failed-emails/retry")
def api_retry_failed_emails(req: RetryFailedReq):
    result = RETRY.start(req.model_dump())
    if not result.get("ok"):
        raise HTTPException(400, result.get("error") or "启动失败")
    return result


@router.get("/api/failed-emails/retry/status")
def api_retry_status():
    return {"ok": True, **RETRY.status()}


@router.post("/api/failed-emails/retry/stop")
def api_retry_stop():
    result = RETRY.stop()
    if not result.get("ok"):
        raise HTTPException(400, result.get("error") or "停止失败")
    return result
