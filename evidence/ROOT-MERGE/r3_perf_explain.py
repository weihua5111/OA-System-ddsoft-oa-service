#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""R3 运行层性能与 DB 计划证据：
1) 网关只读动作并发压测（真实 HTTP /action/invoke，零写入）
2) 关键查询 EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) 计划与耗时

不打印 token/密码；SQL 只读、无中文字面量。
"""
from __future__ import annotations

import concurrent.futures as cf
import datetime
import json
import os
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SCRIPTS = ROOT / "scripts" / "ai-native"
sys.path.insert(0, str(SCRIPTS))
import e2e_im_ai_native as im  # type: ignore  # noqa: E402

BASE = "http://127.0.0.1:8083"
PSQL = r"D:\Program Files\PostgreSQL\18\bin\psql.exe"
OUT_JSON = ROOT / "evidence" / "ROOT-MERGE" / "r3-perf-explain.json"
OUT_MD = ROOT / "evidence" / "ROOT-MERGE" / "R3-PERF-EXPLAIN.md"

READ_CALLS = [
    ("app.list", {}),
    ("org.user.query", {"limit": 20}),
    ("org.user.search", {"keyword": "admin"}),
    ("org.dept.list", {"limit": 20}),
    ("menu.node.list", {}),
    ("org.role.query", {"limit": 20}),
    ("carousel.list", {}),
    ("settings.config.list", {}),
]

EXPLAIN_QUERIES = [
    ("platform.tenant.query (tenant list + 实时 account_count 子查询)",
     "SELECT t.id, t.tenant_id, t.company_name, t.contact_user_name, t.contact_phone, t.package_id, "
     "(SELECT COUNT(*) FROM sys_user u WHERE u.tenant_id = t.tenant_id AND COALESCE(u.del_flag, '0') = '0') AS account_count, "
     "t.status, t.expire_time FROM sys_tenant t WHERE COALESCE(t.del_flag, '0') = '0' ORDER BY t.id ASC LIMIT 20"),
    ("org.user.search (ILIKE keyword)",
     "SELECT u.user_id, u.user_name, u.nick_name, u.dept_id, u.phonenumber FROM sys_user u "
     "WHERE u.del_flag = '0' AND u.tenant_id = '000000' "
     "AND (u.user_name ILIKE '%admin%' OR u.nick_name ILIKE '%admin%' OR COALESCE(u.phonenumber, '') ILIKE '%admin%') "
     "ORDER BY u.user_id ASC LIMIT 20"),
    ("org.user.query (user list join dept)",
     "SELECT u.user_id, u.user_name, u.nick_name, u.dept_id, d.dept_name, u.phonenumber, u.status, u.create_time "
     "FROM sys_user u LEFT JOIN sys_dept d ON d.dept_id = u.dept_id AND d.del_flag = '0' AND d.tenant_id = u.tenant_id "
     "WHERE u.del_flag = '0' AND u.tenant_id = '000000' ORDER BY u.user_id ASC LIMIT 20"),
    ("menu.node.list (sys_menu del_flag=0)",
     "SELECT * FROM sys_menu WHERE del_flag = '0' ORDER BY sort"),
    ("app.list (sys_app del_flag=0)",
     "SELECT * FROM sys_app WHERE COALESCE(del_flag, '0') = '0' ORDER BY sort ASC LIMIT 50"),
    ("carousel.detail (sys_carousel by id)",
     "SELECT * FROM sys_carousel WHERE id = 4"),
    ("carousel.detail (sys_carousel_image by carousel_id)",
     "SELECT * FROM sys_carousel_image WHERE carousel_id = 4 AND COALESCE(del_flag, '0') = '0' ORDER BY sort_order"),
    ("权限码查询 (sys_menu perms IN)",
     "SELECT menu_id FROM sys_menu WHERE perms IN ('system:menu:edit', 'system:menu:add')"),
    ("settings.config.get (system_user_config by user/type)",
     "SELECT * FROM system_user_config WHERE user_id = 1 AND config_type = 'theme-preference' LIMIT 1"),
    ("role_menu 授权查询 (sys_role_menu join sys_menu)",
     "SELECT rm.role_id, m.perms FROM sys_role_menu rm JOIN sys_menu m ON m.menu_id = rm.menu_id WHERE m.perms LIKE 'system:%'"),
]


def now() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def psql_text(sql: str) -> str:
    env = dict(os.environ)
    if not env.get("PGPASSWORD"):
        raise RuntimeError("PGPASSWORD env required")
    r = subprocess.run(
        [PSQL, "-h", "127.0.0.1", "-p", "5432", "-U", "postgres", "-d", "postgres",
         "-t", "-A", "-c", sql],
        capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=60, env=env)
    if r.returncode != 0:
        raise RuntimeError("psql failed: " + (r.stderr or "")[:400])
    return r.stdout or ""


def pct(sorted_vals, p):
    if not sorted_vals:
        return None
    k = min(len(sorted_vals) - 1, max(0, int(round((p / 100.0) * (len(sorted_vals) - 1)))))
    return round(sorted_vals[k], 2)


def invoke_raw(token: str, action: str, args: dict):
    body = {
        "action": action,
        "args": args,
        "requestKey": "r3perf-" + action + "-" + os.urandom(5).hex(),
        "caller": "classic",
        "agent": False,
    }
    attempts = 0
    rate_limited = 0
    t_single = time.perf_counter()
    while attempts < 8:
        attempts += 1
        t_single = time.perf_counter()
        res = im.call("POST", "/action/invoke", token, body, timeout=30, throttle=False)
        if res.get("http") == 429:
            rate_limited += 1
            time.sleep(0.8)
            continue
        break
    ms = (time.perf_counter() - t_single) * 1000.0  # 最后一次非 429 尝试的服务延迟
    b = res.get("body") or {}
    d = b.get("data") if isinstance(b, dict) else None
    ok = res.get("http") == 200 and res.get("code") == 200 and isinstance(d, dict) and d.get("status") == "SUCCESS"
    return {
        "action": action, "ok": bool(ok), "http": res.get("http"), "code": res.get("code"),
        "status": d.get("status") if isinstance(d, dict) else None,
        "gatewayCode": d.get("code") if isinstance(d, dict) else None,
        "ms": round(ms, 2), "attempts": attempts, "rateLimited429": rate_limited,
    }


def walk_plan(node: dict, counts: dict, depth: int = 0):
    if not isinstance(node, dict):
        return
    nt = str(node.get("Node Type") or "")
    counts[nt] = counts.get(nt, 0) + 1
    for ch in node.get("Plans") or []:
        walk_plan(ch, counts, depth + 1)


def explain_one(name: str, sql: str) -> dict:
    stmt = "EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON) " + sql
    raw = psql_text(stmt).strip()
    plan = json.loads(raw)
    p0 = plan[0] if isinstance(plan, list) else plan
    top = (p0.get("Plan") or {}) if isinstance(p0, dict) else {}
    counts: dict = {}
    walk_plan(top, counts)
    return {
        "name": name,
        "sql": sql,
        "executionMs": round(float(p0.get("Execution Time", 0)), 3),
        "planningMs": round(float(p0.get("Planning Time", 0)), 3),
        "topNode": top.get("Node Type"),
        "topRelation": top.get("Relation Name"),
        "topPlanRows": top.get("Plan Rows"),
        "actualRows": top.get("Actual Rows"),
        "nodeTypes": counts,
        "seqScans": [k for k in counts if "Seq Scan" in k],
        "indexUsed": any("Index" in k for k in counts),
    }


def main() -> int:
    out: dict = {"startedAt": now(), "base": BASE}
    token = im.login()
    out["adminLogin"] = "ok"

    # ---------- 并发压测 ----------
    workers = 8
    rounds = 80  # 8 workers * 80 rounds * 8 actions = 640 请求（每 job 一个 action，rounds*8 = 640）
    jobs = []
    for _ in range(rounds):
        for action, args in READ_CALLS:
            jobs.append((action, args))

    # 预热
    for action, args in READ_CALLS[:3]:
        invoke_raw(token, action, args)

    t0 = time.time()
    results = []
    with cf.ThreadPoolExecutor(max_workers=workers) as ex:
        futs = [ex.submit(invoke_raw, token, a, g) for a, g in jobs]
        for f in cf.as_completed(futs):
            try:
                results.append(f.result())
            except Exception as e:  # noqa: BLE001
                results.append({"action": "?", "ok": False, "error": "%s: %s" % (type(e).__name__, str(e)[:120]), "ms": 0})
    elapsed = time.time() - t0

    all_ms = sorted(x["ms"] for x in results)
    ok_rows = [x for x in results if x.get("ok")]
    fail_rows = [x for x in results if not x.get("ok")]
    per_action = {}
    for action, _ in READ_CALLS:
        rows = [x for x in results if x.get("action") == action]
        ms = sorted(x["ms"] for x in rows)
        per_action[action] = {
            "n": len(rows),
            "ok": sum(1 for x in rows if x.get("ok")),
            "p50": pct(ms, 50), "p95": pct(ms, 95), "p99": pct(ms, 99), "max": round(ms[-1], 2) if ms else None,
            "avg": round(sum(ms) / len(ms), 2) if ms else None,
        }
    fail_summary: dict = {}
    for x in fail_rows:
        k = "%s|http=%s|code=%s|gw=%s" % (x.get("action"), x.get("http"), x.get("code"), x.get("gatewayCode"))
        fail_summary[k] = fail_summary.get(k, 0) + 1
    out["concurrency"] = {
        "workers": workers,
        "totalRequests": len(results),
        "elapsedSec": round(elapsed, 2),
        "rps": round(len(results) / elapsed, 2) if elapsed > 0 else None,
        "success": len(ok_rows),
        "failed": len(fail_rows),
        "successRate": round(len(ok_rows) / len(results), 4) if results else None,
        "latencyMs": {
            "avg": round(sum(all_ms) / len(all_ms), 2) if all_ms else None,
            "p50": pct(all_ms, 50), "p95": pct(all_ms, 95), "p99": pct(all_ms, 99),
            "max": round(all_ms[-1], 2) if all_ms else None,
        },
        "perAction": per_action,
        "failuresByKind": fail_summary,
        "rateLimited429Total": sum(int(x.get("rateLimited429") or 0) for x in results),
        "attemptsTotal": sum(int(x.get("attempts") or 1) for x in results),
        "note": "8 并发 × 80 轮 × 8 动作 = 640 请求（每次随机 requestKey，不重放）；仅只读 Action，零业务写入；"
                "客户端不做额外节流（throttle=False），遇 429（容量准入令牌桶）退避 0.8s 重试并如实统计 rateLimited429Total；"
                "ms 为最终成功那次请求的服务延迟",
    }

    # ---------- EXPLAIN ----------
    explains = []
    for name, sql in EXPLAIN_QUERIES:
        try:
            explains.append(explain_one(name, sql))
        except Exception as e:  # noqa: BLE001
            explains.append({"name": name, "sql": sql, "error": "%s: %s" % (type(e).__name__, str(e)[:300])})
    out["explain"] = explains
    out["finishedAt"] = now()

    OUT_JSON.write_text(json.dumps(out, ensure_ascii=False, indent=2), encoding="utf-8")

    c = out["concurrency"]
    lines = [
        "# R3 运行层性能与 EXPLAIN 证据（ROOT-MERGE）",
        "",
        "- 生成时间：%s" % out["finishedAt"],
        "- 被测后端：%s" % BASE,
        "",
        "## 1. 只读动作并发压测",
        "- 并发 %d，总请求 %d，耗时 %ss，吞吐 %s req/s" % (c["workers"], c["totalRequests"], c["elapsedSec"], c["rps"]),
        "- 成功 %d / 失败 %d（成功率 %s）" % (c["success"], c["failed"], c["successRate"]),
        "- 全量延迟 ms：avg=%s p50=%s p95=%s p99=%s max=%s" % (
            c["latencyMs"]["avg"], c["latencyMs"]["p50"], c["latencyMs"]["p95"], c["latencyMs"]["p99"], c["latencyMs"]["max"]),
        "",
        "| 动作 | n | ok | avg(ms) | p50 | p95 | p99 | max |",
        "|---|---|---|---|---|---|---|---|",
    ]
    for a, s in c["perAction"].items():
        lines.append("| `%s` | %s | %s | %s | %s | %s | %s | %s |" % (
            a, s["n"], s["ok"], s["avg"], s["p50"], s["p95"], s["p99"], s["max"]))
    if c["failuresByKind"]:
        lines.append("")
        lines.append("失败分类：`%s`" % json.dumps(c["failuresByKind"], ensure_ascii=False))
    lines += [
        "",
        "## 2. EXPLAIN (ANALYZE, BUFFERS)",
        "| 查询 | 执行耗时(ms) | 规划(ms) | 顶层节点 | 顺序扫描 | 索引使用 |",
        "|---|---|---|---|---|---|",
    ]
    for e in explains:
        if "error" in e:
            lines.append("| %s | ERROR %s | | | | |" % (e["name"], e["error"][:120]))
        else:
            lines.append("| %s | %s | %s | %s | %s | %s |" % (
                e["name"], e["executionMs"], e["planningMs"], e["topNode"],
                ",".join(e["seqScans"]) or "-", e["indexUsed"]))
    lines.append("")
    OUT_MD.write_text("\n".join(lines), encoding="utf-8")

    print("OK concurrency success=%d/%d rps=%s p95=%s explains=%d" % (
        c["success"], c["totalRequests"], c["rps"], c["latencyMs"]["p95"], len(explains)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
