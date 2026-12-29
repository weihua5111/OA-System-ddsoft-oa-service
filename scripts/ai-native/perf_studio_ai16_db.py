#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""STUDIO-AI-16 数据库热路径性能基线（真实 PostgreSQL，独立测试租户，跑完即清理）。

口径：
  - 操作形状严格对齐 StudioAiGenerationRepositoryImpl 的实际 SQL：
      INSERT / selectByRunId / updateRun（jsonb 显式 CAST）/ selectById /
      selectListByCondition（project_id + status + create_time DESC, id DESC LIMIT n）。
  - 慢查询阈值默认 100ms（env AI16_SLOW_MS 可调），超过即计入 slowCount；
    「慢查询为 0」按本脚本自测热路径口径判定。
  - 数据库实例未启用 pg_stat_statements / log_min_duration_statement=-1，
    因此实例级慢日志不在本脚本可控范围，结果里如实登记为局限。
  - 口令只从 PGPASSWORD 或 %APPDATA%/postgresql/pgpass.conf 读取，绝不打印/落盘。

用法：
  py -3 -X utf8 scripts/ai-native/perf_studio_ai16_db.py \
      --out evidence/STUDIO-AI-16/raw/db-perf.json [--iterations 100]
"""
from __future__ import annotations

import argparse
import json
import os
import sys
import time
from datetime import datetime, timezone
from pathlib import Path

try:
    import psycopg2
except ImportError as exc:  # pragma: no cover
    print(f"BLOCKED: psycopg2 不可用: {exc}", file=sys.stderr)
    sys.exit(2)

HOST = os.environ.get("PGHOST", "127.0.0.1")
PORT = int(os.environ.get("PGPORT", "5432"))
DBNAME = os.environ.get("PGDATABASE", "postgres")
USER = os.environ.get("PGUSER", "postgres")

TABLE = "studio_ai_generation"
SLOW_THRESHOLD_MS = float(os.environ.get("AI16_SLOW_MS", "100"))


def resolve_password() -> str:
    env = os.environ.get("PGPASSWORD")
    if env:
        return env
    pgpass = Path(os.environ.get("APPDATA", "")) / "postgresql" / "pgpass.conf"
    if not pgpass.exists():
        raise SystemExit(f"BLOCKED: 未找到 pgpass.conf 且未设置 PGPASSWORD: {pgpass}")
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
    raise SystemExit("BLOCKED: pgpass.conf 中没有匹配 5432/postgres 的条目")


def percentile(sorted_asc: list[float], p: float) -> float:
    if not sorted_asc:
        return 0.0
    rank = int(-(-p * len(sorted_asc) // 1))  # ceil(p*n)
    idx = max(0, min(len(sorted_asc) - 1, rank - 1))
    return sorted_asc[idx]


def stats(samples_ms: list[float]) -> dict:
    if not samples_ms:
        return {"count": 0, "p50Ms": 0.0, "p95Ms": 0.0, "p99Ms": 0.0, "maxMs": 0.0,
                "minMs": 0.0, "meanMs": 0.0, "slowCount": 0}
    asc = sorted(samples_ms)
    slow = sum(1 for v in asc if v >= SLOW_THRESHOLD_MS)
    return {
        "count": len(asc),
        "minMs": round(asc[0], 3),
        "p50Ms": round(percentile(asc, 0.50), 3),
        "p95Ms": round(percentile(asc, 0.95), 3),
        "p99Ms": round(percentile(asc, 0.99), 3),
        "maxMs": round(asc[-1], 3),
        "meanMs": round(sum(asc) / len(asc), 3),
        "slowCount": slow,
    }


def ms(start_ns: int, end_ns: int) -> float:
    return (end_ns - start_ns) / 1_000_000.0


def main() -> int:
    parser = argparse.ArgumentParser(description="STUDIO-AI-16 DB hot-path baseline")
    parser.add_argument("--out", default="evidence/STUDIO-AI-16/raw/db-perf.json")
    parser.add_argument("--iterations", type=int, default=100)
    parser.add_argument("--project-id", type=int, default=7)
    args = parser.parse_args()

    iterations = max(10, args.iterations)
    # tenant_id 列 varchar(20)：固定 16 字符，避免超出列宽
    tenant = f"ai16-{os.getpid() % 10000:04d}-{int(time.time()) % 1000000:06d}"
    run_seed = tenant
    project_id = args.project_id

    conn = psycopg2.connect(host=HOST, port=PORT, dbname=DBNAME, user=USER,
                            password=resolve_password())
    conn.autocommit = False
    cur = conn.cursor()

    cur.execute("SHOW server_version")
    server_version = cur.fetchone()[0]
    cur.execute("SELECT current_database(), current_user")
    db_user = cur.fetchone()
    cur.execute("SHOW log_min_duration_statement")
    log_min_duration = cur.fetchone()[0]
    cur.execute("SHOW shared_preload_libraries")
    preload = cur.fetchone()[0]
    pg_stat_statements = False
    try:
        cur.execute("SELECT 1 FROM pg_extension WHERE extname = 'pg_stat_statements'")
        pg_stat_statements = cur.fetchone() is not None
    except Exception:
        pg_stat_statements = False
    cur.execute(f"SELECT count(*) FROM {TABLE}")
    rows_before = cur.fetchone()[0]
    conn.commit()

    samples: dict[str, list[float]] = {
        "insert": [], "insertCommit": [], "selectByRunId": [], "updateRun": [],
        "updateCommit": [], "selectById": [], "selectListByCondition": [],
        "selectListWithoutStatus": [],
    }

    insert_sql = f"""
        INSERT INTO {TABLE} (
            run_id, tenant_id, project_id, page_id, draft_id, session_id, workai_run_id,
            user_id, intent, status, model_key, reference_type, reference_ref, fidelity,
            prompt_tokens, completion_tokens, latency_ms, repair_count, error_code,
            request_summary, result_summary, created_by, create_time, update_time, del_flag
        ) VALUES (
            %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, CAST(%s AS jsonb),
            %s, %s, %s, %s, %s, CAST(%s AS jsonb), CAST(%s AS jsonb), %s, now(), now(), 0
        ) RETURNING id
    """
    select_run_sql = (f"SELECT * FROM {TABLE} WHERE tenant_id = %s AND run_id = %s "
                      "AND del_flag = 0 LIMIT 1")
    update_sql = f"""
        UPDATE {TABLE} SET status = %s, project_id = %s, page_id = %s, draft_id = %s,
            session_id = %s, workai_run_id = %s, model_key = %s, prompt_tokens = %s,
            completion_tokens = %s, latency_ms = %s, repair_count = %s, error_code = %s,
            update_time = now(), fidelity = CAST(%s AS jsonb), result_summary = CAST(%s AS jsonb)
        WHERE id = %s AND tenant_id = %s
    """
    select_id_sql = f"SELECT * FROM {TABLE} WHERE id = %s AND tenant_id = %s"
    list_sql = (f"SELECT * FROM {TABLE} WHERE del_flag = 0 AND tenant_id = %s AND project_id = %s "
                "AND status = %s ORDER BY create_time DESC, id DESC LIMIT %s")
    list_no_status_sql = (f"SELECT * FROM {TABLE} WHERE del_flag = 0 AND tenant_id = %s "
                          "AND project_id = %s ORDER BY create_time DESC, id DESC LIMIT %s")

    created_ids: list[int] = []
    fidelity_json = json.dumps({"referenceType": None, "rounds": 0}, ensure_ascii=False)
    request_json = json.dumps({"intent": "CREATE_PAGE", "targetType": "NEW_PAGE", "promptChars": 92},
                              ensure_ascii=False)
    result_json = json.dumps({"nodeCount": 34, "draftId": 9001, "repairCount": 0}, ensure_ascii=False)

    try:
        for i in range(iterations):
            run_id = f"{tenant}-run-{i}"
            t0 = time.perf_counter_ns()
            cur.execute(insert_sql, (
                run_id, tenant, project_id, 900 + i, 7000 + i, f"ai16-session-{i}", None,
                "1001", "CREATE_PAGE", "RUNNING", "deepseek-v4.1-flash-1214", None, None,
                fidelity_json, 0, 0, 0, 0, None, request_json, None, "1001",
            ))
            row_id = cur.fetchone()[0]
            t1 = time.perf_counter_ns()
            samples["insert"].append(ms(t0, t1))
            created_ids.append(row_id)
            conn.commit()
            t2 = time.perf_counter_ns()
            samples["insertCommit"].append(ms(t1, t2))

            a0 = time.perf_counter_ns()
            cur.execute(select_run_sql, (tenant, run_id))
            cur.fetchone()
            a1 = time.perf_counter_ns()
            samples["selectByRunId"].append(ms(a0, a1))

            u0 = time.perf_counter_ns()
            cur.execute(update_sql, (
                "SUCCEEDED", project_id, 900 + i, 7000 + i, f"ai16-session-{i}", None,
                "deepseek-v4.1-flash-1214", 1200 + i, 600 + i, 900 + i, 0, None,
                fidelity_json, result_json, row_id, tenant,
            ))
            u1 = time.perf_counter_ns()
            samples["updateRun"].append(ms(u0, u1))
            conn.commit()
            u2 = time.perf_counter_ns()
            samples["updateCommit"].append(ms(u1, u2))

            s0 = time.perf_counter_ns()
            cur.execute(select_id_sql, (row_id, tenant))
            cur.fetchone()
            s1 = time.perf_counter_ns()
            samples["selectById"].append(ms(s0, s1))

            l0 = time.perf_counter_ns()
            cur.execute(list_sql, (tenant, project_id, "SUCCEEDED", 20))
            cur.fetchall()
            l1 = time.perf_counter_ns()
            samples["selectListByCondition"].append(ms(l0, l1))

            n0 = time.perf_counter_ns()
            cur.execute(list_no_status_sql, (tenant, project_id, 20))
            cur.fetchall()
            n1 = time.perf_counter_ns()
            samples["selectListWithoutStatus"].append(ms(n0, n1))
            conn.commit()

        # EXPLAIN ANALYZE：列表查询计划（看是否走 idx_studio_ai_generation_project）
        cur.execute("EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) " + list_sql,
                    (tenant, project_id, "SUCCEEDED", 20))
        plan = cur.fetchone()[0]
        plan_json = plan[0] if isinstance(plan, list) and plan else plan
        plan_node = plan_json.get("Plan", {}) if isinstance(plan_json, dict) else {}
        explain = {
            "sql": "SELECT * FROM studio_ai_generation WHERE del_flag=0 AND tenant_id=? AND project_id=? "
                   "AND status=? ORDER BY create_time DESC, id DESC LIMIT ?",
            "planNodeType": plan_node.get("Node Type"),
            "indexName": plan_node.get("Index Name"),
            "planRows": plan_node.get("Plan Rows"),
            "actualRows": plan_node.get("Actual Rows"),
            "executionTimeMs": round(float(plan_json.get("Execution Time", 0.0)), 3),
            "planningTimeMs": round(float(plan_json.get("Planning Time", 0.0)), 3),
        }
        conn.commit()
    finally:
        try:
            conn.rollback()
            cur.execute(f"DELETE FROM {TABLE} WHERE tenant_id = %s", (tenant,))
            deleted = cur.rowcount
            conn.commit()
            cur.execute(f"SELECT count(*) FROM {TABLE} WHERE tenant_id = %s", (tenant,))
            remaining_tenant = cur.fetchone()[0]
        except Exception as cleanup_exc:  # noqa: BLE001
            deleted = -1
            remaining_tenant = -1
            print(f"WARN: 清理测试租户失败: {cleanup_exc}", file=sys.stderr)
            conn.rollback()

    try:
        cur.execute(f"SELECT count(*) FROM {TABLE}")
        rows_after = cur.fetchone()[0]
    except Exception:
        rows_after = None
    conn.close()

    op_results = {name: stats(vals) for name, vals in samples.items()}
    total_slow = sum(item["slowCount"] for item in op_results.values())

    result = {
        "schemaVersion": "studio.ai16-db-perf/v1",
        "generatedAt": datetime.now(timezone.utc).astimezone().isoformat(timespec="seconds"),
        "runner": "scripts/ai-native/perf_studio_ai16_db.py",
        "database": {
            "host": HOST,
            "port": PORT,
            "database": DBNAME,
            "user": db_user[1],
            "serverVersion": server_version,
        },
        "table": TABLE,
        "testTenant": tenant,
        "projectId": project_id,
        "iterations": iterations,
        "slowThresholdMs": SLOW_THRESHOLD_MS,
        "slowCount": total_slow,
        "ops": op_results,
        "explain": explain,
        "instanceSettings": {
            "logMinDurationStatement": log_min_duration,
            "sharedPreloadLibraries": preload,
            "pgStatStatementsInstalled": pg_stat_statements,
        },
        "rowsBefore": rows_before,
        "rowsAfter": rows_after,
        "cleanup": {
            "deletedTenantRows": deleted,
            "remainingTenantRows": remaining_tenant,
        },
        "limitations": [
            "数据库实例未安装 pg_stat_statements 扩展、log_min_duration_statement=-1，"
            "实例级慢查询日志未启用；本结果仅覆盖脚本实测的 studio_ai_generation 热路径 SQL。",
            "测量客户端与数据库同机（127.0.0.1），不含跨机网络 RTT。",
            "测试数据量固定为单测试租户 %d 行，未覆盖表数据增长后的长时间漂移。" % iterations,
        ],
    }

    out_path = Path(args.out)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    for name, st in op_results.items():
        print(f"[AI16-DB] {name:24s} n={st['count']} p50={st['p50Ms']}ms "
              f"p95={st['p95Ms']}ms p99={st['p99Ms']}ms max={st['maxMs']}ms slow={st['slowCount']}")
    print(f"[AI16-DB] slowCount={total_slow} threshold={SLOW_THRESHOLD_MS}ms "
          f"cleanupDeleted={deleted} remainingTenantRows={remaining_tenant} -> {out_path}")
    return 0 if remaining_tenant == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
