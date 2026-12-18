"""全局运行日志总线：内存环形缓冲 + 实时订阅，供 WebUI/APK 的实时日志窗口使用。"""
from __future__ import annotations

import logging
import queue
import threading
import time
from collections import deque

_MAX_RECENT = 500
_MAX_SUBSCRIBER_QUEUE = 500

_lock = threading.Lock()
_counter = 0
_recent: deque[dict] = deque(maxlen=_MAX_RECENT)
_subscribers: list[queue.Queue] = []


def publish(level: str, source: str, message: str, **extra) -> dict:
    global _counter
    level = (level or "INFO").upper()
    message = str(message or "")
    with _lock:
        _counter += 1
        entry = {
            "id": _counter,
            "ts": time.time(),
            "level": level,
            "source": str(source or "app"),
            "message": message,
        }
        entry.update({k: v for k, v in extra.items() if v not in (None, "")})
        _recent.append(entry)
        for q in list(_subscribers):
            try:
                q.put_nowait(entry)
            except queue.Full:
                try:
                    q.get_nowait()
                except queue.Empty:
                    pass
                try:
                    q.put_nowait(entry)
                except queue.Full:
                    pass
    return entry


def info(source: str, message: str, **extra) -> dict:
    return publish("INFO", source, message, **extra)


def warning(source: str, message: str, **extra) -> dict:
    return publish("WARNING", source, message, **extra)


def error(source: str, message: str, **extra) -> dict:
    return publish("ERROR", source, message, **extra)


def snapshot(limit: int = 200, after_id: int = 0) -> list[dict]:
    with _lock:
        items = list(_recent)
    after = max(0, int(after_id or 0))
    if after:
        items = [entry for entry in items if int(entry.get("id") or 0) > after]
        limit = max(1, min(int(limit or 200), _MAX_RECENT))
        return items[:limit]
    limit = max(1, min(int(limit or 200), _MAX_RECENT))
    return items[-limit:]


def clear() -> None:
    with _lock:
        _recent.clear()


def subscribe() -> queue.Queue:
    q: queue.Queue = queue.Queue(maxsize=_MAX_SUBSCRIBER_QUEUE)
    with _lock:
        _subscribers.append(q)
        history = list(_recent)
    for entry in history[-200:]:
        try:
            q.put_nowait(entry)
        except queue.Full:
            break
    return q


def unsubscribe(q: queue.Queue) -> None:
    with _lock:
        if q in _subscribers:
            _subscribers.remove(q)


class BusLogHandler(logging.Handler):
    """把后端 logging 记录转发到全局日志总线。"""

    def emit(self, record: logging.LogRecord):
        try:
            if record.name.startswith("uvicorn.error"):
                return
            publish(record.levelname, record.name, record.getMessage())
        except Exception:
            pass


def attach_to_root_logger() -> None:
    root = logging.getLogger()
    if any(isinstance(h, BusLogHandler) for h in root.handlers):
        return
    handler = BusLogHandler()
    handler.setLevel(logging.INFO)
    root.addHandler(handler)
