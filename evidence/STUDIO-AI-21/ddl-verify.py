# -*- coding: utf-8 -*-
"""
STUDIO-AI-21 DDL 验证脚本（单连接单事务内执行，最后 ROLLBACK，不留 schema 漂移）。

步骤：
  1. CREATE SCHEMA tmp_studio_ai_21_verify_<pid> 并 SET search_path；
  2. 执行迁移 script/ddl/postgresql/migrations/V20270214_04__studio_ai_vision.sql；
  3. 校验 studio_vision_asset 表（21 列 列名/类型/非空）、2 个索引（部分唯一索引 + 时间索引）、表/列 COMMENT；
  4. 重复执行迁移验证幂等；
  5. 样例 CRUD：INSERT → SELECT → UPDATE → 同租户同 sha 唯一约束拒绝 → 不同租户允许同 sha
     → del_flag='1' 软删行不占用部分唯一索引 → DELETE；
  6. 执行回滚 script/ddl/postgresql/rollbacks/V20270214_04__studio_ai_vision__down.sql；
  7. 校验表/索引消失、回滚可重复执行；
  8. ROLLBACK 清理临时 schema。

口令读取：环境变量 PGPASSWORD，否则从 %APPDATA%/postgresql/pgpass.conf 解析（不打印口令）。
用法：py evidence/STUDIO-AI-21/ddl-verify.py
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
MIGRATION = REPO / "script/ddl/postgresql/migrations/V20270214_04__studio_ai_vision.sql"
ROLLBACK = REPO / "script/ddl/postgresql/rollbacks/V20270214_04__studio_ai_vision__down.sql"

HOST = os.environ.get("PGHOST", "127.0.0.1")
PORT = int(os.environ.get("PGPORT", "5432"))
DBNAME = os.environ.get("PGDATABASE", "postgres")
USER = os.environ.get("PGUSER", "postgres")
SCHEMA = f"tmp_studio_ai_21_verify_{os.getpid()}"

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
        check(query_one(cur, "SELECT to_regclass('studio_vision_asset') IS NOT NULL")[0],
              "迁移创建 studio_vision_asset 表")

        # 2) 列校验
        cur.execute("""
            SELECT a.attname, format_type(a.atttypid, a.atttypmod), a.attnotnull
            FROM pg_attribute a
            JOIN pg_class c ON c.oid = a.attrelid
            JOIN pg_namespace n ON n.oid = c.relnamespace
            WHERE c.relname = 'studio_vision_asset' AND n.nspname = %s
              AND a.attnum > 0 AND NOT a.attisdropped
            ORDER BY a.attnum
        """, (SCHEMA,))
        columns = {row[0]: (row[1], row[2]) for row in cur.fetchall()}
        expected = {
            "id": ("bigint", True),
            "tenant_id": ("character varying(20)", True),
            "project_id": ("bigint", False),
            "owner_id": ("character varying(64)", True),
            "asset_name": ("character varying(255)", True),
            "format": ("character varying(16)", True),
            "mime_type": ("character varying(64)", True),
            "file_size": ("bigint", True),
            "width": ("integer", True),
            "height": ("integer", True),
            "sha256": ("character varying(64)", True),
            "storage_ref": ("character varying(512)", True),
            "exif_stripped": ("boolean", True),
            "metadata_stripped": ("boolean", True),
            "virus_scan_status": ("character varying(32)", True),
            "status": ("character varying(16)", True),
            "create_by": ("character varying(64)", True),
            "create_time": ("timestamp without time zone", True),
            "update_by": ("character varying(64)", False),
            "update_time": ("timestamp without time zone", True),
            "del_flag": ("character(1)", True),
        }
        check(len(columns) == len(expected), "列数量 = 21", f"actual={len(columns)} expected={len(expected)}")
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
            WHERE t.relname = 'studio_vision_asset' AND n.nspname = %s
        """, (SCHEMA,))
        indexes = {row[0]: row[1] for row in cur.fetchall()}
        for idx in ("uk_studio_vision_asset_tenant_sha", "idx_studio_vision_asset_tenant_time"):
            check(idx in indexes, f"索引 {idx}", indexes.get(idx, ""))
        uk_def = indexes.get("uk_studio_vision_asset_tenant_sha", "")
        check("UNIQUE" in uk_def and "WHERE" in uk_def, "uk_studio_vision_asset_tenant_sha 为部分唯一索引",
              uk_def)
        check("DESC" in indexes.get("idx_studio_vision_asset_tenant_time", ""),
              "idx_studio_vision_asset_tenant_time 按 create_time DESC",
              indexes.get("idx_studio_vision_asset_tenant_time", ""))

        # 4) COMMENT
        table_comment = query_one(cur, """
            SELECT obj_description(c.oid, 'pg_class')
            FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
            WHERE c.relname = 'studio_vision_asset' AND n.nspname = %s
        """, (SCHEMA,))[0]
        check(bool(table_comment and "视觉复刻受管参考图资产" in table_comment), "表 COMMENT 已设置")
        cur.execute("""
            SELECT col_description(c.oid, a.attnum)
            FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
            JOIN pg_attribute a ON a.attrelid = c.oid
                 AND a.attname IN ('tenant_id','format','storage_ref','exif_stripped','virus_scan_status','status')
            WHERE c.relname = 'studio_vision_asset' AND n.nspname = %s
        """, (SCHEMA,))
        commented = [row[0] for row in cur.fetchall() if row[0]]
        check(len(commented) == 6, "关键列 COMMENT 已设置（tenant_id/format/storage_ref/exif_stripped/virus_scan_status/status）",
              f"count={len(commented)}")

        # 5) 幂等：重复执行迁移
        cur.execute(migration_sql)
        check(True, "迁移可重复执行（幂等）")

        # 6) 样例 CRUD
        cur.execute("""
            INSERT INTO studio_vision_asset
              (tenant_id, project_id, owner_id, asset_name, format, mime_type, file_size, width, height,
               sha256, storage_ref, exif_stripped, metadata_stripped, virus_scan_status, status,
               create_by, create_time, update_time, del_flag)
            VALUES
              (%s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, true, true, %s, %s, %s, now(), now(), '0')
            RETURNING id
        """, ("t1", 7, "1001", "sample.png", "PNG", "image/png", 12345, 1440, 900,
              "a" * 64, "t1/" + ("a" * 64) + ".png", "CLEAN", "ACTIVE", "1001"))
        row_id = cur.fetchone()[0]
        check(isinstance(row_id, int) and row_id > 0, "样例 INSERT 返回自增 id", f"id={row_id}")

        cur.execute("""
            SELECT tenant_id, owner_id, format, width, height, exif_stripped, metadata_stripped,
                   virus_scan_status, status, del_flag
            FROM studio_vision_asset WHERE id = %s
        """, (row_id,))
        row = cur.fetchone()
        check(row == ("t1", "1001", "PNG", 1440, 900, True, True, "CLEAN", "ACTIVE", "0"),
              "样例 SELECT 读回列值", f"row={row}")

        cur.execute("""
            UPDATE studio_vision_asset SET asset_name = %s, status = %s, update_by = %s, update_time = now()
            WHERE id = %s
        """, ("renamed.png", "BLOCKED", "1002", row_id))
        cur.execute("SELECT asset_name, status, update_by FROM studio_vision_asset WHERE id = %s", (row_id,))
        check(cur.fetchone() == ("renamed.png", "BLOCKED", "1002"), "样例 UPDATE")

        # 部分唯一索引：同租户同 sha（del_flag='0'）拒绝重复
        cur.execute("SAVEPOINT sp_dup")
        try:
            cur.execute("""
                INSERT INTO studio_vision_asset
                  (tenant_id, owner_id, asset_name, format, mime_type, file_size, width, height,
                   sha256, storage_ref, create_by)
                VALUES ('t1', '1001', 'dup.png', 'PNG', 'image/png', 1, 1, 1, %s, 't1/dup.png', '1001')
            """, ("a" * 64,))
            duplicate_rejected = False
        except psycopg2.Error:
            duplicate_rejected = True
        finally:
            cur.execute("ROLLBACK TO SAVEPOINT sp_dup")
        check(duplicate_rejected, "uk_studio_vision_asset_tenant_sha 拒绝同租户重复 sha256")

        # 不同租户允许相同 sha256
        cur.execute("""
            INSERT INTO studio_vision_asset
              (tenant_id, owner_id, asset_name, format, mime_type, file_size, width, height,
               sha256, storage_ref, create_by)
            VALUES ('t2', '2001', 'other.png', 'PNG', 'image/png', 1, 1, 1, %s, 't2/other.png', '2001')
        """, ("a" * 64,))
        check(True, "不同租户可登记相同 sha256")

        # 软删行（del_flag='1'）不占用部分唯一索引
        cur.execute("""
            INSERT INTO studio_vision_asset
              (tenant_id, owner_id, asset_name, format, mime_type, file_size, width, height,
               sha256, storage_ref, create_by, del_flag)
            VALUES ('t1', '1001', 'deleted.png', 'PNG', 'image/png', 1, 1, 1, %s, 't1/deleted.png', '1001', '1')
        """, ("a" * 64,))
        check(True, "del_flag='1' 软删行不占用部分唯一索引")

        cur.execute("DELETE FROM studio_vision_asset WHERE id = %s", (row_id,))
        check(cur.rowcount == 1, "样例 DELETE 影响 1 行")

        # 7) 回滚脚本
        cur.execute(rollback_sql)
        check(query_one(cur, "SELECT to_regclass('studio_vision_asset') IS NULL")[0],
              "回滚脚本移除 studio_vision_asset 表")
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
