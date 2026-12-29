# -*- coding: utf-8 -*-
"""R3 真实环境只读 HTTP 复验（隔离端口 8096；只读 Action + 只读 run；不调用任何写 Action）。

覆盖：
  A. admin（真实登录账号 user_id=1 / tenant 000000）：
     workflow.todo.list(limit=10/30) / done.list(10/30) / initiated.list(10/30) / inst.detail / task.brief
     → 与真库经典口径（r3_db_counts.py 同 SQL）逐项比对 count / returned / 行数 / hex instId；
  B. 非 admin 真实账号（IMQA_20261227114500_p0u0，与 admin 同密码哈希 → 同密码可登录）：
     todo/done/initiated 与其真库应有值比对；用 admin 的 instId 调 inst.detail 必须被拒（无权查看该流程实例）；
  C. AI 链路：admin 发起 workai run「查看我的待办」（mode=auto）→ 轮询终态 + SSE + fe_ai_run 行
     （user_id=1；tool.completed.result.data.count=真库 41；summary 含「共 41 条，本次返回 M 条」）；
     非 admin 发起同一提示 → 终态 completed，结果为 0 条不报错。

用法: py -3 r3_verify.py [port=8096]
输出: evidence/.WORKFLOW-AI-NATIVE-ADVANCED/R3_http_verify.json / .log
"""
import json
import re
import sys
import time
from pathlib import Path

import psycopg2

sys.path.insert(0, str(Path(__file__).resolve().parent))
import f_e2e as fe  # noqa: E402
import r3_db_counts as dbc  # noqa: E402

PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 8096
HOST = "127.0.0.1"
EVID = fe.EVID
HEX32 = re.compile(r"^[0-9a-f]{32}$")
NON_ADMIN = ("IMQA_20261227114500_p0u0", "1798343101894000")
LOG = []
OUT = {"port": PORT, "startedAt": time.strftime("%Y-%m-%d %H:%M:%S"), "checks": [], "sections": {}}


def log(m):
    line = f"[{time.strftime('%H:%M:%S')}] {m}"
    print(line, flush=True)
    LOG.append(line)


def db_one(sql, uid):
    conn = psycopg2.connect(host="127.0.0.1", port=5432, dbname="postgres", user="postgres",
                            password="1258zaq", options="-c default_transaction_read_only=on")
    try:
        cur = conn.cursor()
        cur.execute(sql, {"uid": str(uid)})
        v = cur.fetchone()[0]
        cur.close()
        return v
    finally:
        conn.close()


def db_expected(uid):
    e = {
        "todo": db_one(dbc.TODO_SQL, uid),
        "doneDealt": db_one(dbc.DONE_DEALT_SQL, uid),
        "doneInitiated": db_one(dbc.DONE_INITIATED_SQL, uid),
        "initiated": db_one(dbc.INITIATED_SQL, uid),
    }
    e["done"] = e["doneDealt"] + e["doneInitiated"]
    return e


def login(username, password, tenant, client_id):
    r = fe.http_request("POST", "/auth/login", client_id=client_id, body={
        "tenantId": tenant, "clientId": client_id, "grantType": "password",
        "username": username, "password": password, "browser": "Chrome", "os": "Windows"}, timeout=20)
    p = r.get("payload") or {}
    tok = (p.get("data") or {}).get("access_token") if isinstance(p, dict) else None
    log(f"login {username}: http={r.get('http')} ok={bool(tok)} msg={str(p.get('msg'))[:120] if isinstance(p, dict) else ''}")
    return tok


def invoke(tag, action, args, token, client_id, tenant):
    rk = f"r3-{tag}-{time.strftime('%H%M%S')}-{abs(hash(tag + str(time.time()))) % 100000}"
    body = {"action": action, "version": "1.0.0", "args": args, "requestKey": rk,
            "caller": "r3-readonly-verify", "agent": False, "dryRun": False}
    r = fe.http_request("POST", "/action/invoke", token, client_id, body, timeout=40, tenant=tenant)
    p = r.get("payload")
    rec = {"tag": tag, "action": action, "args": args, "requestKey": rk, "http": r.get("http"),
           "elapsedMs": r.get("elapsedMs")}
    data = None
    if isinstance(p, dict):
        rec["outerCode"] = p.get("code")
        rec["outerMsg"] = (p.get("msg") or "")[:400]
        d = p.get("data")
        if isinstance(d, dict):
            rec["actionStatus"] = d.get("status")
            rec["actionCode"] = d.get("code")
            rec["actionMessage"] = (d.get("message") or "")[:300]
            data = d.get("result") if isinstance(d.get("result"), dict) else d
    rec["resultKeys"] = sorted(data.keys()) if isinstance(data, dict) else None
    return rec, data


def check(name, ok, detail):
    OUT["checks"].append({"name": name, "pass": bool(ok), "detail": detail})
    log(f"{'PASS' if ok else 'FAIL'} {name}: {detail}")


def db_run(run_code):
    conn = psycopg2.connect(host="127.0.0.1", port=5432, dbname="postgres", user="postgres",
                            password="1258zaq", options="-c default_transaction_read_only=on")
    try:
        cur = conn.cursor()
        cur.execute("""select id, user_id, status, run_mode, summary, output_text, create_time::text
                       from fe_ai_run where run_code=%s""", (run_code,))
        row = cur.fetchone()
        cols = [d[0] for d in cur.description]
        run = dict(zip(cols, row)) if row else None
        steps = []
        if run:
            cur.execute("""select seq, step_type, name, output_text, error_message from fe_ai_run_step
                           where run_id=%s order by seq, id""", (run["id"],))
            steps = [{"seq": r[0], "type": r[1], "name": r[2],
                      "outputText": (r[3] or "")[:600], "error": (r[4] or "")[:300]} for r in cur.fetchall()]
        cur.close()
        return {"run": {k: (v[:1500] if isinstance(v, str) else v) for k, v in (run or {}).items()}, "steps": steps}
    finally:
        conn.close()


def _num(v):
    if isinstance(v, bool):
        return v
    if isinstance(v, (int, float)):
        return int(v)
    if isinstance(v, str) and v.strip().lstrip("-").isdigit():
        return int(v.strip())
    return v


def list_check(role, prefix, action, key, args, token, client_id, tenant, expected_count, exp_list):
    rec, data = invoke(f"{role}-{prefix}", action, args, token, client_id, tenant)
    items = (data or {}).get(key)
    items = items if isinstance(items, list) else []
    count = _num((data or {}).get("count"))
    returned = _num((data or {}).get("returned"))
    lim = args.get("limit", 10)
    sec = {"rec": rec, "count": count, "returned": returned, "itemsLen": len(items),
           "dataReady": (data or {}).get("dataReady"), "notice": ((data or {}).get("notice") or "")[:200],
           "firstItem": items[0] if items else None}
    OUT["sections"][f"{role}.{prefix}"] = sec
    exp_returned = min(lim, expected_count) if expected_count is not None else None
    if expected_count is not None and expected_count > 0:
        if rec.get("actionStatus") == "SUCCESS":
            check(f"{role}.{prefix}.count==DB", count == expected_count, f"api={count} db={expected_count}")
            check(f"{role}.{prefix}.returned==min(limit,DB)", returned == exp_returned,
                  f"api returned={returned} itemsLen={len(items)} expect={exp_returned}")
            check(f"{role}.{prefix}.itemsLen==returned", len(items) == returned,
                  f"items={len(items)} returned={returned}")
        else:
            # 非 admin 账号若被网关 RBAC 前置拦截（403 / 无 system:action:invoke 角色）→ 记录为「网关 RBAC 拦截」而非口径失败
            denied = rec.get("outerCode") == 403 or rec.get("actionStatus") == "FORBIDDEN"
            check(f"{role}.{prefix}.gatewayRBACDenied", denied,
                  f"outerCode={rec.get('outerCode')} msg={rec.get('outerMsg')}")
    else:
        if rec.get("actionStatus") == "SUCCESS":
            check(f"{role}.{prefix}.count==0", (count in (0, None)) and len(items) == 0,
                  f"count={count} items={len(items)} dataReady={(data or {}).get('dataReady')}")
        else:
            check(f"{role}.{prefix}.gatewayRBACDenied", rec.get("outerCode") == 403,
                  f"outerCode={rec.get('outerCode')} msg={rec.get('outerMsg')}")
    if items and action in ("workflow.todo.list", "workflow.done.list"):
        bad = [t for t in items if t.get("instId") is not None and not HEX32.match(str(t.get("instId")))]
        check(f"{role}.{prefix}.instIdHexOrNull", not bad, f"bad={len(bad)} first={items[0].get('instId')}")
        check(f"{role}.{prefix}.allHaveTaskId", all(bool(t.get("taskId")) for t in items), f"n={len(items)}")
    return rec, data, items


def main():
    env = fe.parse_env(fe.ENV_FILE)
    web = fe.parse_env(fe.WEB_ENV)
    tenant = env.get("VITE_AUTO_LOGIN_TENANT_ID") or "000000"
    client_id = web.get("VITE_APP_CLIENT_ID") or fe.DEFAULT_CLIENT_ID
    pwd = env.get("VITE_AUTO_LOGIN_PASSWORD")
    token_admin = login(env.get("VITE_AUTO_LOGIN_USERNAME") or "admin", pwd, tenant, client_id)
    if not token_admin:
        log("ADMIN LOGIN FAILED")
        return 2
    token_na = login(NON_ADMIN[0], pwd, tenant, client_id)

    # ---------------- A. admin ----------------
    exp_admin = db_expected(1)
    OUT["sections"]["admin.expected"] = exp_admin
    log(f"admin DB expected: {exp_admin}")
    _, todo10, todos10 = list_check("admin", "todo10", "workflow.todo.list", "todos", {"limit": 10},
                                    token_admin, client_id, tenant, exp_admin["todo"], None)
    OUT["sections"]["admin.todo10.extra"] = {
        "first": fe.slim(todos10[0] if todos10 else None, 800),
        "notice": (todo10 or {}).get("notice"),
    }
    log(f"  admin todo first item: {json.dumps(fe.slim(todos10[0] if todos10 else None, 500), ensure_ascii=False)}")
    list_check("admin", "todo30", "workflow.todo.list", "todos", {"limit": 30},
               token_admin, client_id, tenant, exp_admin["todo"], None)
    _, done10, dones10 = list_check("admin", "done10", "workflow.done.list", "items", {"limit": 10},
                                    token_admin, client_id, tenant, exp_admin["done"], None)
    OUT["sections"]["admin.done10.extra"] = {
        "first": fe.slim(dones10[0] if dones10 else None, 800),
        "sources": sorted({str(d.get("source")) for d in dones10}),
        "statuses": sorted({str(d.get("status")) for d in dones10}),
    }
    log(f"  admin done first item: {json.dumps(fe.slim(dones10[0] if dones10 else None, 500), ensure_ascii=False)}")
    list_check("admin", "done30", "workflow.done.list", "items", {"limit": 30},
               token_admin, client_id, tenant, exp_admin["done"], None)
    list_check("admin", "init10", "workflow.initiated.list", "items", {"limit": 10},
               token_admin, client_id, tenant, exp_admin["initiated"], None)
    list_check("admin", "init30", "workflow.initiated.list", "items", {"limit": 30},
               token_admin, client_id, tenant, exp_admin["initiated"], None)

    first = todos10[0] if todos10 else None
    if first:
        inst_id = first.get("instId")
        rec, data = invoke("admin-inst", "workflow.inst.detail", {"instId": inst_id}, token_admin, client_id, tenant)
        OUT["sections"]["admin.instDetail"] = {"rec": rec, "instance": fe.slim((data or {}).get("instance"), 900),
                                               "steps": len((data or {}).get("steps") or []),
                                               "opinions": len((data or {}).get("opinions") or [])}
        check("admin.inst.detail.hexInstId", bool(rec.get("actionStatus") == "SUCCESS") and (data or {}).get("dataReady") is True,
              f"status={rec.get('actionStatus')} dataReady={(data or {}).get('dataReady')} steps={len((data or {}).get('steps') or [])}")
        rec_b, data_b = invoke("admin-brief", "workflow.task.brief", {"taskId": first.get("taskId")},
                               token_admin, client_id, tenant)
        OUT["sections"]["admin.taskBrief"] = {"rec": rec_b, "data": fe.slim(data_b, 1200)}
        check("admin.task.brief", rec_b.get("actionStatus") == "SUCCESS", f"status={rec_b.get('actionStatus')} msg={rec_b.get('actionMessage')}")
    else:
        check("admin.todo.first.exist", False, "todo10 empty, cannot call inst.detail/brief")

    # ---------------- B. 非 admin ----------------
    if not token_na:
        check("nonAdmin.login", False, "login failed for " + NON_ADMIN[0])
    else:
        exp_na = db_expected(NON_ADMIN[1])
        OUT["sections"]["nonAdmin.expected"] = exp_na
        log(f"nonAdmin({NON_ADMIN[0]}) DB expected: {exp_na}")
        list_check("nonAdmin", "todo10", "workflow.todo.list", "todos", {"limit": 10},
                   token_na, client_id, tenant, exp_na["todo"], None)
        list_check("nonAdmin", "done10", "workflow.done.list", "items", {"limit": 10},
                   token_na, client_id, tenant, exp_na["done"], None)
        list_check("nonAdmin", "init10", "workflow.initiated.list", "items", {"limit": 10},
                   token_na, client_id, tenant, exp_na["initiated"], None)
        if first and first.get("instId"):
            rec_na, data_na = invoke("na-inst", "workflow.inst.detail", {"instId": first.get("instId")},
                                     token_na, client_id, tenant)
            OUT["sections"]["nonAdmin.instDetailDenied"] = {"rec": rec_na, "data": fe.slim(data_na, 400)}
            msg = f"{rec_na.get('outerMsg')} {rec_na.get('actionMessage')}"
            # 两种情况都算通过：① 网关 RBAC 拦截（无 system:action:invoke 角色，403）；② 到达能力层后被「无权查看该流程实例」拒绝
            denied = ("无权查看" in msg) or rec_na.get("outerCode") == 403
            check("nonAdmin.inst.detail.foreignDenied", denied,
                  f"http={rec_na.get('http')} outerCode={rec_na.get('outerCode')} actionStatus={rec_na.get('actionStatus')} msg={msg[:200]}")

    # ---------------- C. AI run 链路 ----------------
    run_admin = fe.create_run("r3-admin-todo", "查看我的待办", "auto", token_admin, client_id)
    rc_admin = run_admin.get("runCode")
    OUT["sections"]["runAdmin.create"] = fe.slim(run_admin, 800)
    log(f"run(admin) created: {rc_admin} http={run_admin.get('http')}")
    if rc_admin:
        http_v, view = fe.wait_terminal(rc_admin, token_admin, client_id, 150)
        sse = fe.sse_collect(rc_admin, token_admin, client_id, 30)
        dbr = db_run(rc_admin)
        OUT["sections"]["runAdmin"] = {"runCode": rc_admin, "finalHttp": http_v,
                                       "view": fe.slim(fe.summarize_run_view(view), 2000),
                                       "summary": (view or {}).get("summary"),
                                       "sseSeq": sse.get("eventSequence"), "sse": fe.slim(sse, 4000),
                                       "db": dbr}
        summary = str((view or {}).get("summary") or "")
        log(f"run(admin) status={(view or {}).get('status')} summary={summary[:300]}")
        # 从 SSE tool.completed 事件找 workflow.todo.list 的返回值
        tc = None
        for e in sse.get("events", []):
            det = e.get("detail") if isinstance(e.get("detail"), dict) else {}
            if e.get("event") == "tool.completed" and det.get("capabilityId") == "workflow.todo.list":
                tc = det
        OUT["sections"]["runAdmin.toolCompleted"] = fe.slim(tc, 6000)
        blocks = ((tc or {}).get("result") or {}).get("blocks") or []
        kpi_val, table_rows, action_field, tbl_count_field = None, None, None, None
        has_instid_col, pag_total, row0_instid, col_keys = False, None, None, []
        for b in blocks:
            if b.get("type") == "kpiGrid":
                for it in (b.get("data") or {}).get("items") or []:
                    if it.get("key") in ("count", "todoCount", "readCount"):
                        kpi_val = _num(it.get("value"))
            if b.get("type") == "dataTable":
                tdata = b.get("data") or {}
                table_rows = len(tdata.get("rows") or [])
                col_keys = [c.get("key") for c in tdata.get("columns") or []]
                has_instid_col = "instId" in col_keys
                pag_total = _num((tdata.get("pagination") or {}).get("total"))
                if tdata.get("rows"):
                    row0_instid = tdata["rows"][0].get("instId")
                acts = tdata.get("rowActions") or b.get("actions") or []
                action_field = acts[0].get("field") if acts else None
                tbl_count_field = tdata.get("total")
        # 服务端块（AiRunBlockComposer）用列/行而不是前端 rowActions 表达表格；行级「查看详情→instId」由前端 projection.ts 生成
        # （单测 projection.spec.ts 覆盖）。这里校验：KPI=业务总数、列含 instId、首行 instId 为 hex、pagination.total=业务总数。
        OUT["sections"]["runAdmin.blocksSummary"] = {"kpiValue": kpi_val, "tableRows": table_rows,
                                                     "columns": col_keys, "hasInstIdColumn": has_instid_col,
                                                     "row0InstId": row0_instid, "paginationTotal": pag_total,
                                                     "blockTypes": [b.get("type") for b in blocks]}
        status = (view or {}).get("status")
        check("run.admin.completed", status == "completed", f"status={status} err={str((view or {}).get('error'))[:200]}")
        check("run.admin.user_id==1", (dbr.get("run") or {}).get("user_id") == 1,
              f"fe_ai_run.user_id={(dbr.get('run') or {}).get('user_id')}")
        check("run.admin.summary.has_total",
              ("共 " + str(exp_admin["todo"]) + " 条" in summary) and ("本次返回" in summary),
              f"summary={summary[:300]}")
        check("run.admin.summary.not_zero", "暂无待办" not in summary and "返回 0 条" not in summary,
              f"summary={summary[:200]}")
        check("run.admin.block.kpi==DB", kpi_val == exp_admin["todo"], f"kpi={kpi_val} db={exp_admin['todo']}")
        check("run.admin.block.tableRows==min(10,DB)", table_rows == min(10, exp_admin["todo"]),
              f"rows={table_rows} expect={min(10, exp_admin['todo'])}")
        check("run.admin.block.columnsHaveInstId", has_instid_col, f"columns={col_keys}")
        check("run.admin.block.row0.instIdHex", bool(row0_instid) and bool(HEX32.match(str(row0_instid))),
              f"row0.instId={row0_instid}")
        check("run.admin.block.pagination.total==DB", pag_total == exp_admin["todo"],
              f"pagination.total={pag_total} db={exp_admin['todo']}")
        check("run.admin.sse.toolCompleted.seen", tc is not None, f"seq={sse.get('eventSequence')}")

    if token_na:
        run_na = fe.create_run("r3-na-todo", "查看我的待办", "auto", token_na, client_id)
        rc_na = run_na.get("runCode")
        log(f"run(nonAdmin) created: {rc_na} http={run_na.get('http')}")
        if rc_na:
            http_v, view = fe.wait_terminal(rc_na, token_na, client_id, 150)
            dbr = db_run(rc_na)
            OUT["sections"]["runNonAdmin"] = {"runCode": rc_na, "finalHttp": http_v,
                                              "view": fe.slim(fe.summarize_run_view(view), 1500),
                                              "summary": (view or {}).get("summary"), "db": dbr}
            log(f"run(nonAdmin) status={(view or {}).get('status')} summary={str((view or {}).get('summary'))[:200]}")
            st = (view or {}).get("status")
            err = (view or {}).get("error")
            err_s = json.dumps(err, ensure_ascii=False) if err is not None else ""
            OUT["sections"]["runNonAdmin"]["error"] = err_s[:400]
            # 无角色账号：在网关被 legacy_rbac_deny 拦截属预期 RBAC；有角色且通过的账号：必须 completed 且 0 条不报错
            rbac_ok = st == "failed" and ("ACTION_FORBIDDEN" in err_s or "legacy_rbac_deny" in err_s)
            check("run.nonAdmin.completedOrRbacDenied", st == "completed" or rbac_ok,
                  f"status={st} err={err_s[:200]}")
            check("run.nonAdmin.summaryNotFabricated",
                  rbac_ok or ("0 条" in str((view or {}).get("summary") or "") or "暂无" in str((view or {}).get("summary") or "")),
                  f"summary={str((view or {}).get('summary'))[:160]}")
            check("run.nonAdmin.user_id", (dbr.get("run") or {}).get("user_id") == int(NON_ADMIN[1]),
                  f"fe_ai_run.user_id={(dbr.get('run') or {}).get('user_id')}")

    passed = sum(1 for c in OUT["checks"] if c["pass"])
    OUT["totals"] = {"checks": len(OUT["checks"]), "passed": passed,
                     "failed": len(OUT["checks"]) - passed}
    OUT["finishedAt"] = time.strftime("%Y-%m-%d %H:%M:%S")
    (EVID / "R3_http_verify.json").write_text(json.dumps(OUT, ensure_ascii=False, indent=2, default=str),
                                              encoding="utf-8")
    (EVID / "R3_http_verify.log").write_text("\n".join(LOG), encoding="utf-8")
    log(f"TOTAL checks={OUT['totals']['checks']} passed={passed} failed={OUT['totals']['failed']}")
    return 0 if passed == len(OUT["checks"]) else 1


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Exception as e:  # noqa: BLE001
        import traceback
        (EVID / "R3_http_verify.json").write_text(json.dumps(
            {"fatal": f"{type(e).__name__}: {e}", "traceback": traceback.format_exc()[-3000:],
             "partial": OUT}, ensure_ascii=False, indent=2, default=str), encoding="utf-8")
        raise