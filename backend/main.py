import os
from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
import psycopg
from psycopg.rows import dict_row

app = FastAPI(title="Manfi API", version="0.2.0")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=False,
    allow_methods=["GET"],
    allow_headers=["Authorization", "Content-Type"],
)

def db():
    url = os.getenv("DATABASE_URL")
    if not url:
        raise RuntimeError("DATABASE_URL is not configured")
    conn = psycopg.connect(url, row_factory=dict_row, connect_timeout=8)
    # Keep Manfi data isolated from other applications sharing this Neon project.
    conn.execute("SET search_path TO manfi")
    return conn

@app.get("/")
def root():
    return {"service": "manfi-api", "status": "ok", "version": "0.2.0"}

@app.get("/health")
def health():
    try:
        with db() as conn:
            with conn.cursor() as cur:
                cur.execute("SELECT current_schema() AS schema_name, COUNT(*) AS table_count FROM information_schema.tables WHERE table_schema = current_schema()")
                row = cur.fetchone()
        if not row or row["schema_name"] != "manfi" or row["table_count"] < 11:
            raise RuntimeError("Manfi schema is not ready")
        return {"status": "healthy", "database": "connected", "schema": "manfi", "tables": row["table_count"]}
    except Exception:
        raise HTTPException(status_code=503, detail="Manfi database is not ready")
