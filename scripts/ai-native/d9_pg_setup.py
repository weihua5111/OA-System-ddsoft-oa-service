#!/usr/bin/env python3
"""为 D9 可执行验收准备独立 PostgreSQL 库并执行真实迁移。

凭据仅来自环境变量 D9_PG_PASSWORD，不写入脚本、证据或仓库。
"""
from __future__ import annotations

import json
import os
import sys
from pathlib import Path

import psycopg2

ROOT = Path(__file__).resolve().parents[2]
MIGRATIONS = ROOT / "script/ddl/postgresql/migrations"
DB = "oa_d9_e2e_20261225"
FILES = [
    "V20270106_01__open_api_governance.sql",
    "V20270109_01__event_backbone.sql",
    "V20270205_01__d9_mobile_workbench.sql",
    "V20270205_02__d9_identity_mapping.sql",
    "V20270205_03__d9_payment_governance.sql",
    "V20270205_04__d9_open_platform.sql",
]


def main() -> int:
    password = os.environ.get("D9_PG_PASSWORD")
    if not password:
        print("缺少环境变量 D9_PG_PASSWORD", file=sys.stderr)
        return 2
    conn = psycopg2.connect(host="127.0.0.1", port=5432, dbname="postgres",
                            user="postgres", password=password)
    conn.autocommit = True
    try:
        with conn.cursor() as cur:
            cur.execute("SELECT 1 FROM pg_database WHERE datname = %s", (DB,))
            if cur.fetchone():
                cur.execute(f"SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = %s AND pid <> pg_backend_pid()", (DB,))
                cur.execute(f"DROP DATABASE {DB}")
            cur.execute(f"CREATE DATABASE {DB}")
    finally:
        conn.close()

    db = psycopg2.connect(host="127.0.0.1", port=5432, dbname=DB,
                          user="postgres", password=password)
    db.autocommit = True
    applied = []
    try:
        with db.cursor() as cur:
            for name in FILES:
                sql = (MIGRATIONS / name).read_text(encoding="utf-8")
                cur.execute(sql)
                applied.append(name)
            cur.execute("""
                SELECT tablename FROM pg_tables
                WHERE schemaname = 'public' AND tablename LIKE 'sys_d9_%'
                ORDER BY tablename
            """)
            tables = [r[0] for r in cur.fetchall()]
    finally:
        db.close()
    print(json.dumps({"database": DB, "migrations": applied, "d9Tables": tables}, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
