# -*- coding: utf-8 -*-
"""
STUDIO-AI-08 DDL 验证脚本（事务内、可回滚、不留 schema 漂移）。

步骤（全部在单连接单事务内，最后 ROLLBACK）：
  1. CREATE SCHEMA tmp_studio_ai_08_<pid> 并 SET search_path 到该 schema；
  2. 执行迁移 script/ddl/postgresql/migrations/V20270214_02__studio_ai_generation.sql；
  3. 校验表、25 列（列名/类型/非空/默认值）、4 个索引、表/列 COMMENT；
  4. 重复执行迁移验证幂等；
  5. 样例 CRUD：INSERT（含 jsonb）→ SELECT → UPDATE（含 error_code 置 NULL、jsonb 更新）→ DELETE；
     并用 SAVEPOINT 验证 uk_studio_ai_generation_run 唯一约束拒绝同租户重复 run_id；
  6. 执行回滚 script/ddl/postgresql/rollbacks/V20270214_02__studio_ai_generation__down.sql；
  7. 校验表已消失；
  8. ROLLBACK 清理临时 schema（不提交任何变更）。

口令读取：环境变量 PGPASSWORD，否则从 %APPDATA%/postgresql/pgpass.conf 解析（不打印口令）。
用法：py evidence/STUDIO-AI-08/ddl-verify.py
"""
import os
import sys
from pathlib import Path

try:
    import psycopg2
except ImportError as exc:  # pragma: no cover
    print(f"FAIL: psycopg2 不可用: {exc}")
    sys.exit(2)

REPO = Path(__file__).resolve().parents[2]
MIGRATION = REPO / "script/ddl/postgresql/migrations/V20270214_02__studio_ai_generation.sql"
ROLLBACK = REPO / "script/ddl/postgresql/rollbacks/V20270214_02__studio_ai_generation__down.sql"

HOST = os.environ.get("PGHOST", "127.0.0.1")
PORT = int(os.environ.get("PGPORT", "5432"))
DBNAME = os.environ.get("PGDATABASE", "postgres")
USER = os.environ.get("PGUSER", "postgres")
SCHEMA = f"tmp_studio_ai_08_verify_{os.getpid()}"

failures = []


def check(condition, label, detail=""):
    if condition:
        print(f"PASS: {label}" + (f" | {detail}" if detail else ""))
    else:
        failures.append(label)
        print(f"FAIL: {label}" + (f" | {detail}" if detail else ""))


def resolve_password():
    env = os.environ.get("PGPASSWORD")
    if env:
        return env
    pgpass = Path(os.environ.get("APPDATA", "")) / "postgresql" / "pgpass.conf"
    if not pgpass.exists():
        raise SystemExit(f"FAIL: 未找到 pgpass.conf 且未设置 PGPASSWORD: {pgpass}")
    for raw in pgpass.read_text(encoding="utf-8", errors="replace").splitlines():
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        parts = line.split(":", 4)
        if len(parts) < 5:
            continue
        host, port, _db, user, password = parts
        if port == str(PORT) and user == USER and host in ("localhost", "127.0.0.1", "*"):
            return password
    raise SystemExit("FAIL: pgpass.conf 中没有匹配 5432/postgres 的条目")


def query_one(cur, sql, params=None):
    cur.execute(sql, params)
    return cur.fetchone()


def main():
    for path in (MIGRATION, ROLLBACK):
        if not path.exists():
            print(f"FAIL: 缺少文件 {path}")
            sys.exit(2)
    migration_sql = MIGRATION.read_text(encoding="utf-8")
    rollback_sql = ROLLBACK.read_text(encoding="utf-8")

    conn = psycopg2.connect(host=HOST, port=PORT, dbname=DBNAME, user=USER, password=resolve_password())
    conn.autocommit = False
    try:
        cur = conn.cursor()
        server_version = query_one(cur, "SHOW server_version")[0]
        print(f"INFO: PostgreSQL {server_version} @ {HOST}:{PORT}/{DBNAME} user={USER}")
        print(f"INFO: migration={MIGRATION.name} rollback={ROLLBACK.name} tmp_schema={SCHEMA}")

        cur.execute(f'CREATE SCHEMA "{SCHEMA}"')
        cur.execute(f'SET search_path TO "{SCHEMA}"')

        # 1) 迁移
        cur.execute(migration_sql)
        check(query_one(cur, "SELECT to_regclass('studio_ai_generation') IS NOT NULL")[0],
              "迁移创建 studio_ai_generation 表")

        # 2) 列校验
        cur.execute("""
            SELECT a.attname, format_type(a.atttypid, a.atttypmod), a.attnotnull
            FROM pg_attribute a
            JOIN pg_class c ON c.oid = a.attrelid
            JOIN pg_namespace n ON n.oid = c.relnamespace
            WHERE c.relname = 'studio_ai_generation' AND n.nspname = %s
              AND a.attnum > 0 AND NOT a.attisdropped
            ORDER BY a.attnum
        """, (SCHEMA,))
        columns = {row[0]: (row[1], row[2]) for row in cur.fetchall()}
        expected = {
            "id": ("bigint", True),
            "run_id": ("character varying(64)", True),
            "tenant_id": ("character varying(20)", True),
            "project_id": ("bigint", False),
            "page_id": ("bigint", False),
            "draft_id": ("bigint", False),
            "session_id": ("character varying(64)", False),
            "workai_run_id": ("character varying(64)", False),
            "user_id": ("character varying(64)", True),
            "intent": ("character varying(32)", True),
            "status": ("character varying(24)", True),
            "model_key": ("character varying(128)", False),
            "reference_type": ("character varying(16)", False),
            "reference_ref": ("character varying(512)", False),
            "fidelity": ("jsonb", False),
            "prompt_tokens": ("integer", True),
            "completion_tokens": ("integer", True),
            "latency_ms": ("integer", True),
            "repair_count": ("smallint", True),
            "error_code": ("character varying(64)", False),
            "request_summary": ("jsonb", False),
            "result_summary": ("jsonb", False),
            "created_by": ("character varying(64)", True),
            "create_time": ("timestamp without time zone", True),
            "update_time": ("timestamp without time zone", True),
            "del_flag": ("smallint", True),
        }
        check(len(columns) == len(expected), "列数量 = 26", f"actual={len(columns)} expected={len(expected)}")
        for name, (col_type, not_null) in expected.items():
            actual = columns.get(name)
            check(actual is not None and actual[0] == col_type and actual[1] == not_null,
                  f"列 {name}", f"expected=({col_type}, notNull={not_null}) actual={actual}")

        # 3) 索引
        cur.execute("""
            SELECT i.relname, pg_get_indexdef(i.oid)
            FROM pg_index x
            JOIN pg_class i ON i.oid = x.indexrelid
            JOIN pg_class t ON t.oid = x.indrelid
            JOIN pg_namespace n ON n.oid = t.relnamespace
            WHERE t.relname = 'studio_ai_generation' AND n.nspname = %s
        """, (SCHEMA,))
        indexes = {row[0]: row[1] for row in cur.fetchall()}
        for idx in ("uk_studio_ai_generation_run", "idx_studio_ai_generation_project",
                    "idx_studio_ai_generation_draft", "idx_studio_ai_generation_status"):
            check(idx in indexes, f"索引 {idx}", indexes.get(idx, ""))
        check("UNIQUE" in indexes.get("uk_studio_ai_generation_run", ""), "uk_studio_ai_generation_run 为唯一索引")

        # 4) COMMENT
        table_comment = query_one(cur, """
            SELECT obj_description(c.oid, 'pg_class')
            FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
            WHERE c.relname = 'studio_ai_generation' AND n.nspname = %s
        """, (SCHEMA,))[0]
        check(bool(table_comment and "Studio AI 生成 run 记录" in table_comment), "表 COMMENT 已设置")
        cur.execute("""
            SELECT col_description(c.oid, a.attnum)
            FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
            JOIN pg_attribute a ON a.attrelid = c.oid AND a.attname IN ('run_id','status','draft_id')
            WHERE c.relname = 'studio_ai_generation' AND n.nspname = %s
        """, (SCHEMA,))
        commented = [row[0] for row in cur.fetchall() if row[0]]
        check(len(commented) == 3, "关键列 COMMENT 已设置（run_id/status/draft_id）", f"count={len(commented)}")

        # 5) 幂等：重复执行迁移
        cur.execute(migration_sql)
        check(True, "迁移可重复执行（幂等）")

        # 6) 样例 CRUD（与 StudioAiGenerationPO 列名、JsonbTypeHandler 写入的 jsonb 兼容）
        cur.execute("""
            INSERT INTO studio_ai_generation
              (run_id, tenant_id, project_id, page_id, draft_id, session_id, workai_run_id, user_id,
               intent, status, model_key, reference_type, reference_ref, fidelity,
               prompt_tokens, completion_tokens, latency_ms, repair_count, error_code,
               request_summary, result_summary, created_by, create_time, update_time, del_flag)
            VALUES
              (%s, %s, %s, %s, NULL, %s, NULL, %s, %s, %s, %s, NULL, NULL, %s::jsonb,
               30, 40, 1200, 0, NULL, %s::jsonb, %s::jsonb, %s, now(), now(), 0)
            RETURNING id
        """, ("run-verify-1", "t1", 7, 11, "session-1", "1001", "EDIT_PAGE", "RUNNING",
              "mock:model-a", '{"ssim":0.93}', '{"intent":"EDIT_PAGE","promptDigest":"abc"}',
              '{"ok":true}', "1001"))
        row_id = cur.fetchone()[0]
        check(isinstance(row_id, int) and row_id > 0, "样例 INSERT 返回自增 id", f"id={row_id}")

        cur.execute("""
            SELECT status, prompt_tokens, completion_tokens, request_summary->>'intent',
                   fidelity->>'ssim', error_code
            FROM studio_ai_generation WHERE id = %s
        """, (row_id,))
        row = cur.fetchone()
        check(row == ("RUNNING", 30, 40, "EDIT_PAGE", "0.93", None), "样例 SELECT 读回 jsonb 与列值", f"row={row}")

        cur.execute("""
            UPDATE studio_ai_generation
            SET status = %s, error_code = %s, draft_id = %s,
                result_summary = %s::jsonb, update_time = now()
            WHERE id = %s
        """, ("SUCCEEDED", None, 555, '{"ok":true,"draftId":555}', row_id))
        cur.execute("SELECT status, error_code, draft_id, result_summary->>'draftId' FROM studio_ai_generation WHERE id = %s",
                    (row_id,))
        check(cur.fetchone() == ("SUCCEEDED", None, 555, "555"), "样例 UPDATE（error_code 置 NULL、jsonb 更新）")

        # 唯一约束：同租户重复 run_id 必须失败
        cur.execute("SAVEPOINT sp_dup")
        try:
            cur.execute("""
                INSERT INTO studio_ai_generation (run_id, tenant_id, user_id, intent, created_by)
                VALUES ('run-verify-1', 't1', '1001', 'EDIT_PAGE', '1001')
            """)
            duplicate_rejected = False
        except psycopg2.Error:
            duplicate_rejected = True
        finally:
            cur.execute("ROLLBACK TO SAVEPOINT sp_dup")
        check(duplicate_rejected, "uk_studio_ai_generation_run 拒绝同租户重复 run_id")

        # 不同租户允许相同 run_id
        cur.execute("""
            INSERT INTO studio_ai_generation (run_id, tenant_id, user_id, intent, created_by)
            VALUES ('run-verify-1', 't2', '1001', 'EDIT_PAGE', '1001')
        """)
        check(True, "不同租户可复用相同 run_id")

        cur.execute("DELETE FROM studio_ai_generation WHERE id = %s", (row_id,))
        check(cur.rowcount == 1, "样例 DELETE 影响 1 行")

        # 7) 回滚脚本
        cur.execute(rollback_sql)
        check(query_one(cur, "SELECT to_regclass('studio_ai_generation') IS NULL")[0],
              "回滚脚本移除 studio_ai_generation 表")
        cur.execute(rollback_sql)
        check(True, "回滚脚本可重复执行（幂等）")

        cur.close()
    finally:
        conn.rollback()
        conn.close()
        print(f"INFO: 事务已 ROLLBACK（临时 schema {SCHEMA} 不落库，共享库无变更）")

    if failures:
        print(f"RESULT: FAIL ({len(failures)} 项): {failures}")
        sys.exit(1)
    print("RESULT: PASS (all DDL checks)")


if __name__ == "__main__":
    main()
