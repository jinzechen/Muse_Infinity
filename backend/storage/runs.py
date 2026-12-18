"""SQLite runs responsibilities; public compatibility remains in webui.db."""
import time
from typing import Optional
from .connection import _conn, _lock, _transaction


def create_run(run_id: str, email: str, log_path: str) -> None:
    with _lock, _transaction():
        con = _conn()
        con.execute(
            "INSERT INTO runs(run_id, email, status, stage, started_at, log_path) "
            "VALUES (?, ?, 'running', 'initialized', ?, ?)",
            (run_id, email.lower(), time.time(), log_path),
        )


def finish_run(
    run_id: str,
    status: str,
    error: str = "",
    category: str = "",
    stage: str = "",
    email: str = "",
) -> None:
    with _lock, _transaction():
        con = _conn()
        if email:
            con.execute(
                "UPDATE runs SET email=?, status=?, stage=?, finished_at=?, error=?, error_category=? WHERE run_id=?",
                (email.lower(), status, stage or None, time.time(), (error or "")[:500], category or None, run_id),
            )
        else:
            con.execute(
                "UPDATE runs SET status=?, stage=?, finished_at=?, error=?, error_category=? WHERE run_id=?",
                (status, stage or None, time.time(), (error or "")[:500], category or None, run_id),
            )


def update_run_progress(run_id: str, *, stage: str = "", message: str = "", email: str = "") -> None:
    """记录运行中的阶段进度与真实邮箱，供 App 轮询/状态接口实时显示。"""
    fields = []
    params: list = []
    if stage:
        fields.append("stage=?")
        params.append(stage)
    if message is not None and message != "":
        fields.append("progress_message=?")
        params.append(str(message)[:400])
    if email and "@placeholder.local" not in email.lower():
        fields.append("email=?")
        params.append(email.lower())
    if not fields:
        return
    with _lock, _transaction():
        con = _conn()
        con.execute(f"UPDATE runs SET {', '.join(fields)} WHERE run_id=?", (*params, run_id))


def get_run(run_id: str) -> Optional[dict]:
    con = _conn()
    row = con.execute("SELECT * FROM runs WHERE run_id=?", (run_id,)).fetchone()
    return dict(row) if row else None


def list_runs(limit: int = 50) -> list[dict]:
    con = _conn()
    cur = con.execute("SELECT * FROM runs ORDER BY started_at DESC LIMIT ?", (limit,))
    return [dict(r) for r in cur.fetchall()]


def list_failed_emails(limit: int = 100, offset: int = 0, search: str = "") -> list[dict]:
    """按邮箱聚合失败运行记录；排除占位邮箱、已注册邮箱和已有成功运行的邮箱。"""
    con = _conn()
    where = [
        "lower(r.email) NOT LIKE '%@placeholder.local'",
        "NOT EXISTS (SELECT 1 FROM registered g WHERE lower(g.email) = lower(r.email))",
        "NOT EXISTS (SELECT 1 FROM runs d WHERE lower(d.email) = lower(r.email) AND d.status = 'done')",
    ]
    params: list = []
    keyword = (search or "").strip().lower()
    if keyword:
        where.append("lower(r.email) LIKE ?")
        params.append(f"%{keyword}%")
    where_sql = " AND ".join(where)
    sql = f"""
        SELECT lower(r.email) AS email,
               COUNT(*) AS attempts,
               MAX(r.started_at) AS last_ts,
               (SELECT stage FROM runs x WHERE lower(x.email)=lower(r.email)
                 ORDER BY x.started_at DESC LIMIT 1) AS stage,
               (SELECT error_category FROM runs x WHERE lower(x.email)=lower(r.email)
                 ORDER BY x.started_at DESC LIMIT 1) AS error_category,
               (SELECT error FROM runs x WHERE lower(x.email)=lower(r.email)
                 ORDER BY x.started_at DESC LIMIT 1) AS error,
               (SELECT status FROM runs x WHERE lower(x.email)=lower(r.email)
                 ORDER BY x.started_at DESC LIMIT 1) AS last_status
        FROM runs r
        WHERE {where_sql}
        GROUP BY lower(r.email)
        ORDER BY last_ts DESC
        LIMIT ? OFFSET ?
    """
    rows = con.execute(sql, (*params, int(limit), int(offset))).fetchall()
    return [dict(r) for r in rows]


def count_failed_emails(search: str = "") -> int:
    con = _conn()
    where = [
        "lower(r.email) NOT LIKE '%@placeholder.local'",
        "NOT EXISTS (SELECT 1 FROM registered g WHERE lower(g.email) = lower(r.email))",
        "NOT EXISTS (SELECT 1 FROM runs d WHERE lower(d.email) = lower(r.email) AND d.status = 'done')",
    ]
    params: list = []
    keyword = (search or "").strip().lower()
    if keyword:
        where.append("lower(r.email) LIKE ?")
        params.append(f"%{keyword}%")
    sql = f"SELECT COUNT(DISTINCT lower(r.email)) FROM runs r WHERE {' AND '.join(where)}"
    return int(con.execute(sql, params).fetchone()[0])


def failed_emails_summary() -> dict:
    con = _conn()
    base = (
        "FROM runs r WHERE lower(r.email) NOT LIKE '%@placeholder.local' "
        "AND NOT EXISTS (SELECT 1 FROM registered g WHERE lower(g.email)=lower(r.email)) "
        "AND NOT EXISTS (SELECT 1 FROM runs d WHERE lower(d.email)=lower(r.email) AND d.status='done')"
    )
    total = int(con.execute(f"SELECT COUNT(DISTINCT lower(r.email)) {base}").fetchone()[0])
    rows = con.execute(
        f"SELECT lower(r.email) AS email, (SELECT error_category FROM runs x "
        f"WHERE lower(x.email)=lower(r.email) ORDER BY x.started_at DESC LIMIT 1) AS cat {base} "
        f"GROUP BY lower(r.email)"
    ).fetchall()
    by_category: dict[str, int] = {}
    for row in rows:
        key = (row["cat"] or "unknown")
        by_category[key] = by_category.get(key, 0) + 1
    return {"total": total, "by_category": by_category}


def delete_failed_runs(emails: Optional[list[str]] = None, *, all_failed: bool = False) -> int:
    """删除失败运行记录；all_failed 只删除失败列表实际展示的邮箱。"""
    if all_failed:
        emails = [row["email"] for row in list_failed_emails(limit=100000)]
    cleaned = []
    seen = set()
    for raw in emails or []:
        email = str(raw or "").strip().lower()
        if email and email not in seen:
            seen.add(email)
            cleaned.append(email)
    if not cleaned:
        return 0
    total = 0
    with _lock, _transaction():
        con = _conn()
        for index in range(0, len(cleaned), 500):
            part = cleaned[index:index + 500]
            placeholders = ",".join("?" * len(part))
            rc = con.execute(
                f"DELETE FROM runs WHERE status='failed' AND lower(email) IN ({placeholders})",
                part,
            )
            total += rc.rowcount
    return total
