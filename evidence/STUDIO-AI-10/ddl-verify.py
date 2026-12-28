# -*- coding: utf-8 -*-
"""
STUDIO-AI-10 DDL 验证脚本（事务内、可回滚、不留 schema 漂移）。

步骤（全部在单连接单事务内，最后 ROLLBACK）：
  1. CREATE SCHEMA tmp_studio_ai_10_<pid> 并 SET search_path 到该 schema；
  2. 执行迁移 script/ddl/postgresql/migrations/V20270214_05__studio_ai_session.sql；
  3. 校验表、20 列（列名/类型/非空/关键默认值）、3 个索引（含唯一索引）、表/关键列 COMMENT；
  4. 重复执行迁移验证幂等；
  5. 样例 CRUD：INSERT（含 jsonb 历史/选区/最近补丁）→ SELECT 读回 jsonb 运算符 → UPDATE
     （历史追加、错误码写入、base_revision/last_draft_id 更新、error_code 置 NULL）→ DELETE；
     并用 SAVEPOINT 验证 uk_studio_ai_session_sid 唯一约束拒绝同租户重复 session_id、
     不同租户允许相同 session_id；
  6. 执行回滚 script/ddl/postgresql/rollbacks/V20270214_05__studio_ai_session__down.sql；
  7. 校验表已消失且回滚脚本可重复执行；
  8. ROLLBACK 清理临时 schema（不提交任何变更）。

口令读取：环境变量 PGPASSWORD，否则从 %APPDATA%/postgresql/pgpass.conf 解析（不打印口令）。
用法：py evidence/STUDIO-AI-10/ddl-verify.py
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
MIGRATION = REPO / "script/ddl/postgresql/migrations/V20270214_05__studio_ai_session.sql"
ROLLBACK = REPO / "script/ddl/postgresql/rollbacks/V20270214_05__studio_ai_session__down.sql"

HOST = os.environ.get("PGHOST", "127.0.0.1")
PORT = int(os.environ.get("PGPORT", "5432"))
DBNAME = os.environ.get("PGDATABASE", "postgres")
USER = os.environ.get("PGUSER", "postgres")
SCHEMA = f"tmp_studio_ai_10_verify_{os.getpid()}"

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
        check(query_one(cur, "SELECT to_regclass('studio_ai_session') IS NOT NULL")[0],
              "迁移创建 studio_ai_session 表")

        # 2) 列校验（列名/类型/非空/关键默认值）
        cur.execute("""
            SELECT a.attname, format_type(a.atttypid, a.atttypmod), a.attnotnull,
                   pg_get_expr(d.adbin, d.adrelid)
            FROM pg_attribute a
            JOIN pg_class c ON c.oid = a.attrelid
            JOIN pg_namespace n ON n.oid = c.relnamespace
            LEFT JOIN pg_attrdef d ON d.adrelid = a.attrelid AND d.adnum = a.attnum
            WHERE c.relname = 'studio_ai_session' AND n.nspname = %s
              AND a.attnum > 0 AND NOT a.attisdropped
            ORDER BY a.attnum
        """, (SCHEMA,))
        columns = {row[0]: (row[1], row[2], row[3]) for row in cur.fetchall()}
        expected = {
            "id": ("bigint", True),
            "session_id": ("character varying(64)", True),
            "tenant_id": ("character varying(20)", True),
            "project_id": ("bigint", False),
            "page_id": ("bigint", False),
            "user_id": ("character varying(64)", True),
            "title": ("character varying(200)", False),
            "selected_node_ids": ("jsonb", False),
            "selection": ("jsonb", False),
            "base_revision": ("integer", False),
            "last_draft_id": ("bigint", False),
            "last_patch": ("jsonb", False),
            "history": ("jsonb", False),
            "turn_count": ("integer", True),
            "status": ("character varying(16)", True),
            "last_error_code": ("character varying(64)", False),
            "created_by": ("character varying(64)", True),
            "create_time": ("timestamp without time zone", True),
            "update_time": ("timestamp without time zone", True),
            "del_flag": ("smallint", True),
        }
        check(len(columns) == len(expected), "列数量 = 20", f"actual={len(columns)} expected={len(expected)}")
        for name, (col_type, not_null) in expected.items():
            actual = columns.get(name)
            check(actual is not None and actual[0] == col_type and actual[1] == not_null,
                  f"列 {name}", f"expected=({col_type}, notNull={not_null}) actual={actual}")
        defaults = {
            "tenant_id": "000000",
            "turn_count": "0",
            "status": "ACTIVE",
            "del_flag": "0",
        }
        for name, token in defaults.items():
            default_expr = (columns.get(name) or (None, None, None))[2] or ""
            check(token in default_expr, f"列 {name} 默认值含 {token}", f"default={default_expr}")
        id_default = (columns.get("id") or (None, None, None))[2] or ""
        check("nextval" in id_default, "id 为 bigserial 自增", f"default={id_default}")

        # 3) 索引
        cur.execute("""
            SELECT i.relname, pg_get_indexdef(i.oid)
            FROM pg_index x
            JOIN pg_class i ON i.oid = x.indexrelid
            JOIN pg_class t ON t.oid = x.indrelid
            JOIN pg_namespace n ON n.oid = t.relnamespace
            WHERE t.relname = 'studio_ai_session' AND n.nspname = %s
        """, (SCHEMA,))
        indexes = {row[0]: row[1] for row in cur.fetchall()}
        for idx in ("uk_studio_ai_session_sid", "idx_studio_ai_session_page", "idx_studio_ai_session_user"):
            check(idx in indexes, f"索引 {idx}", indexes.get(idx, ""))
        check("UNIQUE" in indexes.get("uk_studio_ai_session_sid", ""),
              "uk_studio_ai_session_sid 为唯一索引")
        check("(tenant_id, session_id)" in indexes.get("uk_studio_ai_session_sid", ""),
              "唯一索引列顺序为 (tenant_id, session_id)", indexes.get("uk_studio_ai_session_sid", ""))
        check("(tenant_id, page_id, update_time DESC)" in indexes.get("idx_studio_ai_session_page", ""),
              "idx_studio_ai_session_page 列顺序", indexes.get("idx_studio_ai_session_page", ""))
        check("(tenant_id, user_id, update_time DESC)" in indexes.get("idx_studio_ai_session_user", ""),
              "idx_studio_ai_session_user 列顺序", indexes.get("idx_studio_ai_session_user", ""))

        # 4) COMMENT
        table_comment = query_one(cur, """
            SELECT obj_description(c.oid, 'pg_class')
            FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
            WHERE c.relname = 'studio_ai_session' AND n.nspname = %s
        """, (SCHEMA,))[0]
        check(bool(table_comment and "Studio AI 多轮编辑会话" in table_comment), "表 COMMENT 已设置",
              str(table_comment))
        cur.execute("""
            SELECT a.attname, col_description(c.oid, a.attnum)
            FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
            JOIN pg_attribute a ON a.attrelid = c.oid AND a.attnum > 0 AND NOT a.attisdropped
            WHERE c.relname = 'studio_ai_session' AND n.nspname = %s
              AND a.attname IN ('session_id','page_id','selected_node_ids','selection','base_revision',
                                'last_draft_id','last_patch','history','turn_count','status','last_error_code')
        """, (SCHEMA,))
        commented = [row[0] for row in cur.fetchall() if row[1]]
        check(len(commented) == 11, "关键列 COMMENT 已设置（11 列）", f"count={len(commented)} {sorted(commented)}")

        # 5) 幂等：重复执行迁移
        cur.execute(migration_sql)
        check(True, "迁移可重复执行（幂等）")
        check(query_one(cur, """
                        SELECT count(*) FROM pg_indexes
                        WHERE schemaname = %s AND tablename = 'studio_ai_session'
                          AND indexname IN ('uk_studio_ai_session_sid', 'idx_studio_ai_session_page',
                                            'idx_studio_ai_session_user')
                    """, (SCHEMA,))[0] == 3, "重复执行迁移后 3 个业务索引仍存在且不重复")

        # 6) 样例 CRUD（与 StudioAiSessionPO 列名、jsonb 写入兼容）
        cur.execute("""
            INSERT INTO studio_ai_session
              (session_id, tenant_id, project_id, page_id, user_id, title,
               selected_node_ids, selection, base_revision, last_draft_id, last_patch, history,
               turn_count, status, last_error_code, created_by, create_time, update_time, del_flag)
            VALUES
              (%s, %s, %s, %s, %s, %s,
               %s::jsonb, %s::jsonb, %s, %s, %s::jsonb, %s::jsonb,
               %s, %s, %s, %s, now(), now(), 0)
            RETURNING id
        """, ("s-verify-1", "t1", 7, 11, "1001", "把标题改成订单管理",
              '["n_old"]', '{"nodeIds":["n_old"]}', 3, 777, '{"ops":["style:n_old"]}', '[]',
              0, "ACTIVE", None, "1001"))
        row_id = cur.fetchone()[0]
        check(isinstance(row_id, int) and row_id > 0, "样例 INSERT 返回自增 id", f"id={row_id}")

        cur.execute("""
            SELECT session_id, tenant_id, page_id, title, selected_node_ids->>0, selection->>'nodeIds',
                   base_revision, last_draft_id, history, turn_count, status, del_flag
            FROM studio_ai_session WHERE id = %s
        """, (row_id,))
        row = cur.fetchone()
        check(row == ("s-verify-1", "t1", 11, "把标题改成订单管理", "n_old", '["n_old"]',
                      3, 777, [], 0, "ACTIVE", 0),
              "样例 SELECT 读回 jsonb 与列值", f"row={row}")

        # 成功一轮后更新上下文
        cur.execute("""
            UPDATE studio_ai_session
            SET history = %s::jsonb, turn_count = 1, last_patch = %s::jsonb,
                last_error_code = NULL, update_time = now()
            WHERE id = %s
        """, ('[{"turn":1,"instruction":"改标题","ops":["style"],"draftId":777}]',
              '{"ops":["style:n_old"],"updated":["n_old"]}', row_id))
        cur.execute("SELECT turn_count, history->0->>'instruction', last_patch->'updated'->>0 "
                    "FROM studio_ai_session WHERE id = %s", (row_id,))
        check(cur.fetchone() == (1, "改标题", "n_old"), "样例 UPDATE（历史追加/最近补丁/轮次计数）")

        # 冲突失败：只更新错误码，历史与 last_draft_id 保持
        cur.execute("""
            UPDATE studio_ai_session
            SET last_error_code = %s, update_time = now()
            WHERE id = %s
        """, ("REVISION_CONFLICT", row_id))
        cur.execute("SELECT last_error_code, turn_count, last_draft_id, history->0->>'instruction' "
                    "FROM studio_ai_session WHERE id = %s", (row_id,))
        check(cur.fetchone() == ("REVISION_CONFLICT", 1, 777, "改标题"),
              "冲突更新只写 last_error_code，历史与 last_draft_id 保留")

        # 唯一约束：同租户重复 session_id 必须失败
        cur.execute("SAVEPOINT sp_dup")
        try:
            cur.execute("""
                INSERT INTO studio_ai_session (session_id, tenant_id, user_id, created_by)
                VALUES ('s-verify-1', 't1', '2002', '2002')
            """)
            duplicate_rejected = False
        except psycopg2.Error:
            duplicate_rejected = True
        finally:
            cur.execute("ROLLBACK TO SAVEPOINT sp_dup")
        check(duplicate_rejected, "uk_studio_ai_session_sid 拒绝同租户重复 session_id")

        # 不同租户允许相同 session_id
        cur.execute("""
            INSERT INTO studio_ai_session (session_id, tenant_id, user_id, created_by)
            VALUES ('s-verify-1', 't2', '1001', '1001')
        """)
        check(True, "不同租户可复用相同 session_id")

        cur.execute("DELETE FROM studio_ai_session WHERE id = %s", (row_id,))
        check(cur.rowcount == 1, "样例 DELETE 影响 1 行")

        # 7) 回滚脚本
        cur.execute(rollback_sql)
        check(query_one(cur, "SELECT to_regclass('studio_ai_session') IS NULL")[0],
              "回滚脚本移除 studio_ai_session 表")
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
