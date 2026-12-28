# -*- coding: utf-8 -*-
"""
STUDIO-AI-09 DDL 验证脚本（事务内、可回滚、不留 schema 漂移）。

步骤（全部在单连接单事务内，最后 ROLLBACK）：
  1. CREATE SCHEMA tmp_studio_ai_09_<pid> 并 SET search_path 到该 schema；
  2. 执行既有基线迁移 V20270202_01 + V20270202_04 建立 studio_ai_draft；
  3. 执行本次迁移 V20270214_03__studio_ai_draft_target.sql；
  4. 校验 target_type 列（varchar(16) NOT NULL DEFAULT 'PAGE_PATCH'）、
     project_id/page_id 可空（attnotnull=false）、索引 idx_studio_ai_draft_target、列 COMMENT；
  5. 重复执行迁移验证幂等；
  6. 样例数据：旧式草稿（带 project/page）默认 PAGE_PATCH；NEW_PROJECT 草稿 project/page 为 NULL 可插入；
     markAppliedTarget 语义更新回填 project_id/page_id 并置 APPLIED；
  7. 执行回滚 V20270214_03__studio_ai_draft_target__down.sql：target_type 列与索引消失、
     project_id/page_id 恢复 NOT NULL、NULL 行回填 0；再次执行回滚验证幂等；
  8. ROLLBACK 清理临时 schema（不提交任何变更）。

口令读取：环境变量 PGPASSWORD，否则从 %APPDATA%/postgresql/pgpass.conf 解析（不打印口令）。
用法：py evidence/STUDIO-AI-09/ddl-verify.py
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
BASE_MIGRATIONS = [
    REPO / "script/ddl/postgresql/migrations/V20270202_01__studio_ai_draft.sql",
    REPO / "script/ddl/postgresql/migrations/V20270202_04__studio_ai_draft_created_by_varchar.sql",
]
MIGRATION = REPO / "script/ddl/postgresql/migrations/V20270214_03__studio_ai_draft_target.sql"
ROLLBACK = REPO / "script/ddl/postgresql/rollbacks/V20270214_03__studio_ai_draft_target__down.sql"

HOST = os.environ.get("PGHOST", "127.0.0.1")
PORT = int(os.environ.get("PGPORT", "5432"))
DBNAME = os.environ.get("PGDATABASE", "postgres")
USER = os.environ.get("PGUSER", "postgres")
SCHEMA = f"tmp_studio_ai_09_verify_{os.getpid()}"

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


def column_meta(cur, table):
    cur.execute("""
        SELECT a.attname, format_type(a.atttypid, a.atttypmod), a.attnotnull, pg_get_expr(d.adbin, d.adrelid)
        FROM pg_attribute a
        JOIN pg_class c ON c.oid = a.attrelid
        JOIN pg_namespace n ON n.oid = c.relnamespace
        LEFT JOIN pg_attrdef d ON d.adrelid = a.attrelid AND d.adnum = a.attnum
        WHERE c.relname = %s AND n.nspname = %s
          AND a.attnum > 0 AND NOT a.attisdropped
        ORDER BY a.attnum
    """, (table, SCHEMA))
    return {row[0]: (row[1], row[2], row[3]) for row in cur.fetchall()}


def main():
    for path in BASE_MIGRATIONS + [MIGRATION, ROLLBACK]:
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

        # 0) 基线表
        for base in BASE_MIGRATIONS:
            cur.execute(base.read_text(encoding="utf-8"))
        check(query_one(cur, "SELECT to_regclass('studio_ai_draft') IS NOT NULL")[0],
              "基线迁移建立 studio_ai_draft")

        # 1) 本次迁移
        cur.execute(migration_sql)
        meta = column_meta(cur, "studio_ai_draft")
        check("target_type" in meta, "迁移新增 target_type 列")
        target_meta = meta.get("target_type", ("", True, None))
        check(target_meta[0] == "character varying(16)", "target_type 类型 varchar(16)", target_meta[0])
        check(target_meta[1] is True, "target_type NOT NULL")
        check(target_meta[2] is not None and "'PAGE_PATCH'" in target_meta[2],
              "target_type 默认值 'PAGE_PATCH'", str(target_meta[2]))
        check(meta.get("project_id", ("", True, None))[1] is False, "project_id 已允许 NULL")
        check(meta.get("page_id", ("", True, None))[1] is False, "page_id 已允许 NULL")

        cur.execute("""
            SELECT indexname FROM pg_indexes
            WHERE schemaname = %s AND tablename = 'studio_ai_draft'
              AND indexname = 'idx_studio_ai_draft_target'
        """, (SCHEMA,))
        check(cur.fetchone() is not None, "索引 idx_studio_ai_draft_target 存在")

        cur.execute("""
            SELECT a.attname, col_description(c.oid, a.attnum)
            FROM pg_attribute a
            JOIN pg_class c ON c.oid = a.attrelid
            JOIN pg_namespace n ON n.oid = c.relnamespace
            WHERE c.relname = 'studio_ai_draft' AND n.nspname = %s
              AND a.attname IN ('target_type', 'project_id', 'page_id') AND a.attnum > 0
        """, (SCHEMA,))
        comments = {row[0]: row[1] for row in cur.fetchall()}
        check(all(comments.get(k) for k in ("target_type", "project_id", "page_id")),
              "target_type/project_id/page_id 列 COMMENT 存在", str(sorted(comments)))

        # 2) 幂等：再执行一次迁移
        cur.execute(migration_sql)
        check(True, "迁移重复执行幂等")

        # 3) 旧式草稿默认 PAGE_PATCH
        cur.execute("""
            INSERT INTO studio_ai_draft (project_id, page_id, task_type, prompt, base_revision, status, created_by)
            VALUES (7, 11, 'UI_GENERATION', '旧式补丁', 3, 'DRAFT', '1001')
            RETURNING id, target_type
        """)
        legacy_id, legacy_target = cur.fetchone()
        check(legacy_target == "PAGE_PATCH", "旧式草稿默认 target_type=PAGE_PATCH", str(legacy_target))

        # 4) NEW_PROJECT 草稿 project_id/page_id 可空
        cur.execute("""
            INSERT INTO studio_ai_draft (project_id, page_id, target_type, task_type, prompt, base_revision, status, created_by)
            VALUES (NULL, NULL, 'NEW_PROJECT', 'UI_GENERATION', '新建项目', 0, 'DRAFT', '1001')
            RETURNING id
        """)
        new_project_id = cur.fetchone()[0]
        check(new_project_id is not None, "NEW_PROJECT 草稿 project_id/page_id 为 NULL 可插入")

        # 5) NEW_PAGE 草稿仅 project_id 非空
        cur.execute("""
            INSERT INTO studio_ai_draft (project_id, page_id, target_type, task_type, prompt, base_revision, status, created_by)
            VALUES (7, NULL, 'NEW_PAGE', 'UI_GENERATION', '新建页面', 0, 'DRAFT', '1001')
            RETURNING id
        """)
        new_page_id = cur.fetchone()[0]
        check(new_page_id is not None, "NEW_PAGE 草稿 page_id 为 NULL 可插入")

        # 6) markAppliedTarget 语义更新（CAS version=1 + status=DRAFT）
        cur.execute("""
            UPDATE studio_ai_draft
               SET status = 'APPLIED', project_id = 700, page_id = 701,
                   applied_revision = 1, applied_version_id = 801, version = version + 1,
                   updated_at = now()
             WHERE id = %s AND version = 1 AND status = 'DRAFT'
        """, (new_project_id,))
        check(cur.rowcount == 1, "markAppliedTarget CAS 更新 1 行", f"rowcount={cur.rowcount}")
        cur.execute("SELECT status, project_id, page_id FROM studio_ai_draft WHERE id = %s", (new_project_id,))
        applied = cur.fetchone()
        check(applied == ("APPLIED", 700, 701), "应用后 status=APPLIED 且回填 project_id/page_id", str(applied))

        # 7) 回滚：target_type 列/索引消失、NOT NULL 恢复、NULL 行回填 0
        cur.execute(rollback_sql)
        meta_after = column_meta(cur, "studio_ai_draft")
        check("target_type" not in meta_after, "回滚移除 target_type 列")
        check(meta_after.get("project_id", ("", False, None))[1] is True, "回滚恢复 project_id NOT NULL")
        check(meta_after.get("page_id", ("", False, None))[1] is True, "回滚恢复 page_id NOT NULL")
        cur.execute("""
            SELECT indexname FROM pg_indexes
            WHERE schemaname = %s AND tablename = 'studio_ai_draft'
              AND indexname = 'idx_studio_ai_draft_target'
        """, (SCHEMA,))
        check(cur.fetchone() is None, "回滚移除 idx_studio_ai_draft_target")
        cur.execute("SELECT project_id, page_id FROM studio_ai_draft WHERE id = %s", (new_page_id,))
        backfilled = cur.fetchone()
        check(backfilled == (7, 0), "回滚对 page_id=NULL 行回填 0", str(backfilled))

        # 8) 回滚幂等
        cur.execute(rollback_sql)
        check(True, "回滚重复执行幂等")

        conn.rollback()
        print("INFO: ROLLBACK 完成，临时 schema 未提交（无 schema 漂移）")
    except Exception as exc:  # noqa: BLE001
        conn.rollback()
        print(f"FAIL: 执行异常: {exc}")
        failures.append(str(exc))
    finally:
        conn.close()

    if failures:
        print(f"RESULT: FAIL ({len(failures)} checks)")
        sys.exit(1)
    print("RESULT: PASS (all DDL checks)")
    sys.exit(0)


if __name__ == "__main__":
    main()
