"""全局运行日志接口：历史快照与 SSE 实时流。"""
from __future__ import annotations

import asyncio
import json
import queue

from fastapi import APIRouter, Query, Request
from fastapi.responses import StreamingResponse

from backend.webui import log_bus
from backend.webui.streams import HEARTBEAT, SSE_HEADERS

router = APIRouter()


@router.get("/api/logs")
def api_logs(limit: int = Query(200, ge=1, le=500), after_id: int = Query(0, ge=0)):
    return {"ok": True, "items": log_bus.snapshot(limit, after_id=after_id)}


@router.get("/api/logs/stream")
async def api_logs_stream(request: Request, limit: int = Query(200, ge=1, le=500)):
    q = log_bus.subscribe()

    async def event_gen():
        try:
            snapshot = log_bus.snapshot(limit)
            yield f"event: snapshot\ndata: {json.dumps(snapshot, ensure_ascii=False)}\n\n"
            while not await request.is_disconnected():
                try:
                    entry = await asyncio.to_thread(q.get, True, 15)
                except queue.Empty:
                    yield ": heartbeat\n\n"
                    continue
                if entry is HEARTBEAT or entry is None:
                    continue
                yield f"event: log\ndata: {json.dumps(entry, ensure_ascii=False)}\n\n"
        finally:
            log_bus.unsubscribe(q)

    return StreamingResponse(event_gen(), media_type="text/event-stream", headers=SSE_HEADERS)
