import base64
import hashlib
import hmac
import json
import os
import re
import time
from typing import Any

import psycopg
from psycopg.rows import dict_row
from fastapi import FastAPI, Header, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

app = FastAPI(title="Manfi API", version="1.0.0")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=False,
    allow_methods=["GET", "POST", "OPTIONS"],
    allow_headers=["Authorization", "Content-Type"],
)

TABLES = {
    "centers", "admin_portals", "teachers", "study_groups", "students",
    "attendance_records", "homework_records", "assessment_tests",
    "test_attempts", "payment_records", "notification_records", "parent_portals",
}
AUTH_PATTERNS = {
    "admin": re.compile(r"^select\s+\*\s+from\s+admin_portals\s+where\s+admin_key\s*=\s*\$1::text\s+limit\s+1$", re.I),
    "teacher": re.compile(r"^select\s+\*\s+from\s+teachers\s+where\s+invite_key\s*=\s*\$1::text\s+limit\s+1$", re.I),
    "teacher_session": re.compile(r"^select\s+\*\s+from\s+teachers\s+where\s+center_id\s*=\s*\$1::text\s+and\s+teacher_uid\s*=\s*\$2::text\s+limit\s+1$", re.I),
    "parent_portal": re.compile(r"^select\s+\*\s+from\s+parent_portals\s+where\s+portal_key\s*=\s*\$1::text\s+limit\s+1$", re.I),
    "parent_student": re.compile(r"^select\s+\*\s+from\s+students\s+where\s+portal_key\s*=\s*\$1::text\s+limit\s+1$", re.I),
}

class QueryInput(BaseModel):
    query: str = Field(min_length=1, max_length=20000)
    params: list[Any] = Field(default_factory=list, max_length=100)

def db():
    url = os.getenv("DATABASE_URL")
    if not url:
        raise RuntimeError("DATABASE_URL is not configured")
    conn = psycopg.connect(url, row_factory=dict_row, connect_timeout=10)
    conn.execute("SET search_path TO manfi")
    return conn

def secret() -> bytes:
    value = os.getenv("SESSION_SECRET", "")
    if len(value) < 32:
        raise RuntimeError("SESSION_SECRET is not configured")
    return value.encode()

def make_token(claims: dict) -> str:
    payload = dict(claims, exp=int(time.time()) + 60 * 60 * 24 * 30)
    raw = base64.urlsafe_b64encode(json.dumps(payload, separators=(",", ":")).encode()).rstrip(b"=")
    sig = hmac.new(secret(), raw, hashlib.sha256).digest()
    return raw.decode() + "." + base64.urlsafe_b64encode(sig).rstrip(b"=").decode()

def read_token(value: str | None) -> dict | None:
    if not value or not value.startswith("Bearer "):
        return None
    try:
        raw, signature = value[7:].split(".", 1)
        expected = base64.urlsafe_b64encode(hmac.new(secret(), raw.encode(), hashlib.sha256).digest()).rstrip(b"=").decode()
        if not hmac.compare_digest(signature, expected):
            return None
        data = json.loads(base64.urlsafe_b64decode(raw + "=" * (-len(raw) % 4)))
        if int(data.get("exp", 0)) < int(time.time()):
            return None
        return data
    except Exception:
        return None

def adapt_numbered_params(sql: str, params: list[Any]) -> tuple[str, list[Any]]:
    """Convert Android $1 placeholders (including Kotlin raw-string \\$1) to psycopg %s."""
    placeholder = r"\\?\$(\d+)"
    indexes = [int(match.group(1)) for match in re.finditer(placeholder, sql)]
    if not indexes:
        return sql, params
    if any(index < 1 or index > len(params) for index in indexes):
        raise HTTPException(400, "SQL parametrlar soni so'rovga mos kelmaydi")
    # Kotlin triple-quoted SQL may contain a literal backslash before each dollar.
    # Consume that optional backslash together with the placeholder.
    adapted_sql = re.sub(placeholder, "%s", sql)
    adapted_params = [params[index - 1] for index in indexes]
    return adapted_sql, adapted_params

def validate_sql(sql: str) -> tuple[str, set[str]]:
    normalized = re.sub(r"\s+", " ", sql.strip()).rstrip(";").strip()
    if ";" in normalized or "--" in normalized or "/*" in normalized or "*/" in normalized:
        raise HTTPException(400, "So'rov formati noto'g'ri")
    if not re.match(r"^(select|insert|update|delete)\b", normalized, re.I):
        raise HTTPException(403, "Bu SQL amali ruxsat etilmagan")
    # INSERT ... ON CONFLICT DO UPDATE is required by teacher, student and group saves.
    # Top-level procedural DO blocks are already rejected by the statement allowlist above.
    if re.search(r"\b(drop|alter|truncate|grant|revoke|copy|call|create|vacuum|attach|detach)\b", normalized, re.I):
        raise HTTPException(403, "Bu SQL amali ruxsat etilmagan")
    if re.search(r"\b(set_config|set\s+role|current_setting|pg_[a-z0-9_]*|dblink|lo_import|lo_export|pg_sleep|setval|nextval)\b", normalized, re.I):
        raise HTTPException(403, "Bu SQL funksiyasiga ruxsat etilmagan")
    mentioned = set(re.findall(r"\b(?:from|join|into)\s+([a-z_][a-z0-9_]*)", normalized, re.I))
    update_match = re.match(r"^update\s+([a-z_][a-z0-9_]*)", normalized, re.I)
    if update_match:
        mentioned.add(update_match.group(1).lower())
    if not mentioned or not mentioned.issubset(TABLES):
        raise HTTPException(403, "Jadvalga murojaat ruxsat etilmagan")
    return normalized, mentioned

def issue_for_auth(kind: str, rows: list[dict]) -> str | None:
    if not rows:
        return None
    row = rows[0]
    if kind == "admin" and row.get("active", True):
        return make_token({"role": "admin", "center_id": row["center_id"]})
    if kind in ("teacher", "teacher_session") and row.get("active", True):
        return make_token({
            "role": "teacher", "center_id": row["center_id"],
            "teacher_id": row["id"], "teacher_uid": row.get("teacher_uid") or "",
        })
    if kind == "parent_portal" and row.get("parent_portal_enabled", True):
        return make_token({
            "role": "parent", "center_id": row["center_id"],
            "student_id": row["student_id"], "portal_key": row["portal_key"],
        })
    if kind == "parent_student":
        return make_token({
            "role": "parent", "center_id": row["center_id"],
            "student_id": row["id"], "portal_key": row["portal_key"],
        })
    return None

def set_scope(conn, claims: dict):
    role = claims.get("role", "")
    conn.execute("SELECT set_config('app.role', %s, true)", (role,))
    conn.execute("SELECT set_config('app.center_id', %s, true)", (str(claims.get("center_id", "")),))
    conn.execute("SELECT set_config('app.teacher_id', %s, true)", (str(claims.get("teacher_id", "")),))
    conn.execute("SELECT set_config('app.teacher_uid', %s, true)", (str(claims.get("teacher_uid", "")),))
    conn.execute("SELECT set_config('app.student_id', %s, true)", (str(claims.get("student_id", "")),))
    conn.execute("SELECT set_config('app.portal_key', %s, true)", (str(claims.get("portal_key", "")),))

@app.api_route("/", methods=["GET", "HEAD"])
def root():
    return health()

@app.api_route("/health", methods=["GET", "HEAD"])
def health():
    try:
        with db() as conn:
            row = conn.execute(
                "SELECT current_schema() AS schema_name, COUNT(*) AS table_count "
                "FROM information_schema.tables WHERE table_schema = current_schema()"
            ).fetchone()
        if not row or row["schema_name"] != "manfi" or row["table_count"] < 12:
            raise RuntimeError("Manfi schema is not ready")
        return {"status": "healthy", "database": "connected", "schema": "manfi", "tables": row["table_count"]}
    except Exception:
        raise HTTPException(503, "Manfi database is not ready")

@app.post("/v1/query")
def query_api(body: QueryInput, authorization: str | None = Header(default=None)):
    sql, tables = validate_sql(body.query)
    claims = read_token(authorization)
    auth_kind = next((kind for kind, pattern in AUTH_PATTERNS.items() if pattern.match(sql)), None)

    if claims is None and auth_kind is None:
        # First-run is limited to creating a new center; its admin portal is inserted atomically.
        if not re.match(r"^insert\s+into\s+centers\b", sql, re.I):
            raise HTTPException(401, "Avval kabinetga kirish kerak")

    with db() as conn:
        if auth_kind:
            # A fresh login lookup may replace an older session on this device.
            conn.execute("SELECT set_config('app.role', 'login', true)")
            conn.execute("SELECT set_config('app.center_id', '', true)")
            conn.execute("SELECT set_config('app.teacher_id', '', true)")
            conn.execute("SELECT set_config('app.teacher_uid', '', true)")
            conn.execute("SELECT set_config('app.student_id', '', true)")
            conn.execute("SELECT set_config('app.portal_key', '', true)")
        elif claims:
            set_scope(conn, claims)
        else:
            conn.execute("SELECT set_config('app.role', 'bootstrap', true)")

        try:
            driver_sql, driver_params = adapt_numbered_params(sql, body.params)
            cursor = conn.execute(driver_sql, driver_params)
            rows = [dict(row) for row in cursor.fetchall()] if cursor.description else []
            row_count = cursor.rowcount if cursor.rowcount >= 0 else len(rows)
            token = issue_for_auth(auth_kind, rows) if auth_kind else None

            # After teacher invite claim, bind the issued session to the UID just written.
            if claims and claims.get("role") == "teacher" and re.match(r"^update\s+teachers\b", sql, re.I):
                uid = str(body.params[0]) if body.params else ""
                if uid:
                    claims["teacher_uid"] = uid
                    token = make_token(claims)

            # Insert the initial admin portal in the same transaction as the new center.
            if not claims and re.match(r"^insert\s+into\s+centers\b", sql, re.I):
                if len(body.params) < 8:
                    raise HTTPException(400, "Markaz yaratish ma'lumotlari to'liq emas")
                center_id = str(body.params[0])
                owner_uid = str(body.params[1])
                center_name = str(body.params[2])
                admin_key = str(body.params[5])
                now_epoch = int(body.params[7])
                conn.execute(
                    "INSERT INTO admin_portals (admin_key, center_id, center_name, owner_uid, active, version, created_at_epoch, updated_at_epoch) "
                    "VALUES (%s, %s, %s, %s, TRUE, 1, %s, %s) "
                    "ON CONFLICT (admin_key) DO UPDATE SET center_id=EXCLUDED.center_id, center_name=EXCLUDED.center_name, "
                    "owner_uid=EXCLUDED.owner_uid, active=TRUE, updated_at_epoch=EXCLUDED.updated_at_epoch",
                    (admin_key, center_id, center_name, owner_uid, now_epoch, now_epoch),
                )
                token = make_token({"role": "admin", "center_id": center_id})
            return {"rows": rows, "rowCount": row_count, "session_token": token}
        except HTTPException:
            raise
        except Exception as exc:
            code = getattr(exc, "sqlstate", "") or ""
            raise HTTPException(400, detail={"message": str(exc), "code": code})
