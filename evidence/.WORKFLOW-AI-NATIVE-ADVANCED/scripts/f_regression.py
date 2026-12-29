# -*- coding: utf-8 -*-
"""G 包回归：todo/done instId 校验 + inst.detail + 4 步链式 run（SSE/chain.resolved）。
只读 Action + agent run；不调用任何写 Action。产物 F_regression_chain.json/.log。
用法: py -3 f_regression.py [port=8096]
"""
import http.client
import json
import re
import socket
import sys
import time
from pathlib import Path

import psycopg2

sys.path.insert(0, str(Path(__file__).resolve().parent))
import f_e2e as fe  # noqa: E402

PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 8096
HOST = "127.0.0.1"
EVID = fe.EVID
HEX32 = re.compile(r"^[0-9a-f]{32}$")
LOG = []


def log(m):
    line = f"[{time.strftime('%H:%M:%S')}] {m}"
    print(line, flush=True)
    LOG.append(line)


def sse_full(run_code, token, client_id, timeout=50.0):
    conn = http.client.HTTPConnection(HOST, PORT, timeout=timeout)
    conn.request("GET", f"/workai/assistant/runs/{run_code}/events", headers={
        "Authorization": "Bearer " + token, "clientid": client_id,
        "Accept": "text/event-stream", "Connection": "close"})
    resp = conn.getresponse()
    events, cur_event, cur_data = [], None, []
    deadline = time.time() + timeout
    terminal = False
    try:
        while time.time() < deadline:
            line = resp.readline()
            if not line:
                break
            text = line.decode("utf-8", "replace").rstrip("\r\n")
            if text == "":
                if cur_data:
                    raw = "\n".join(cur_data)
                    try:
                        obj = json.loads(raw)
                    except Exception:
                        obj = {"_raw": raw[:2000]}
                    etype = obj.get("type") or cur_event or "message"
                    events.append({"event": etype, "payload": obj})
                    if etype in ("run.completed", "run.failed", "run.cancelled"):
                        terminal = True
                        break
                cur_event, cur_data = None, []
            elif text.startswith("event:"):
                cur_event = text[6:].strip()
            elif text.startswith("data:"):
                cur_data.append(text[5:].lstrip())
    except (socket.timeout, TimeoutError, ConnectionError, OSError) as e:
        events.append({"event": "_streamEnd", "payload": {"error": f"{type(e).__name__}: {e}"}})
    conn.close()
    return {"http": resp.status, "terminalSeen": terminal,
            "sequence": [e["event"] for e in events], "events": events}


def db_run_steps(run_code):
    """只读查询 fe_ai_run + fe_ai_run_step 权威计划/步骤输入输出。"""
    try:
        conn = psycopg2.connect(
            host="127.0.0.1", port=5432, dbname="postgres", user="postgres",
            password="1258zaq", options="-c default_transaction_read_only=on")
        cur = conn.cursor()
        cur.execute("""select id,status,error_code,error_message,run_mode,duration_ms,
                              plan_json,state_json,summary,create_time,finished_time
                       from fe_ai_run where run_code=%s""", (run_code,))
        run_cols = [d[0] for d in cur.description]
        run_row = cur.fetchone()
        if not run_row:
            cur.close(); conn.close()
            return {"error": "run not found", "runCode": run_code}
        run = dict(zip(run_cols, run_row))
        for k, v in list(run.items()):
            if isinstance(v, str) and len(v) > 12000:
                run[k] = v[:12000] + "…<truncated>"
        run_id = run["id"]
        cur.execute("""select id,seq,step_type,name,status,input_text,output_text,
                              duration_ms,error_message,create_time
                       from fe_ai_run_step where run_id=%s order by seq,id""", (run_id,))
        step_cols = [d[0] for d in cur.description]
        steps = []
        for row in cur.fetchall():
            d = dict(zip(step_cols, row))
            for k, v in list(d.items()):
                if isinstance(v, str) and len(v) > 8000:
                    d[k] = v[:8000] + "…<truncated>"
            steps.append(d)
        cur.close(); conn.close()
        return {"run": run, "steps": steps}
    except Exception as e:  # noqa: BLE001
        return {"error": f"{type(e).__name__}: {e}"}


def brief_todo(t):
    return {k: t.get(k) for k in ("taskId", "instId", "processInstanceId", "taskName",
                                  "title", "businessType", "createTime") if k in t}


def main():
    env = fe.parse_env(fe.ENV_FILE)
    web = fe.parse_env(fe.WEB_ENV)
    tenant = env.get("VITE_AUTO_LOGIN_TENANT_ID") or "000000"
    client_id = web.get("VITE_APP_CLIENT_ID") or fe.DEFAULT_CLIENT_ID
    lr = fe.http_request("POST", "/auth/login", client_id=client_id, body={
        "tenantId": tenant, "clientId": client_id, "grantType": "password",
        "username": env.get("VITE_AUTO_LOGIN_USERNAME"),
        "password": env.get("VITE_AUTO_LOGIN_PASSWORD"),
        "browser": "Chrome", "os": "Windows"})
    token = (lr.get("payload") or {}).get("data", {}).get("access_token")
    if not token:
        log(f"LOGIN FAILED {lr}")
        return 2
    log(f"login ok tokenLen={len(token)} port={PORT}")
    out = {"port": PORT, "startedAt": time.strftime("%Y-%m-%d %H:%M:%S"), "sections": {}}

    # 1) todo.list
    todo_rec = fe.invoke_action("reg-todo", "workflow.todo.list", {"limit": 10}, token, client_id, tenant)
    out["sections"]["todoList"] = todo_rec
    todo_result = ((todo_rec.get("responseData") or {}).get("result") or {})
    todos = todo_result.get("todos") or []
    todo_check = {"count": todo_result.get("count"), "len": len(todos),
                  "dataReady": todo_result.get("dataReady"), "notice": todo_result.get("notice"),
                  "items": [brief_todo(t) for t in todos[:10]],
                  "allHaveTaskId": all(bool(t.get("taskId")) for t in todos) if todos else False,
                  "allHaveHexInstId": all(bool(HEX32.match(str(t.get("instId") or ""))) for t in todos) if todos else False,
                  "hexInstIdExamples": [t.get("instId") for t in todos[:3]]}
    out["todoCheck"] = todo_check
    log(f"todo.list count={todo_check['count']} len={len(todos)} allTaskId={todo_check['allHaveTaskId']} "
        f"allHexInstId={todo_check['allHaveHexInstId']} examples={todo_check['hexInstIdExamples']}")
    for t in todos[:3]:
        log(f"  TODO {json.dumps(brief_todo(t), ensure_ascii=False)[:300]}")

    # 2) done.list
    done_rec = fe.invoke_action("reg-done", "workflow.done.list", {"limit": 5}, token, client_id, tenant)
    out["sections"]["doneList"] = done_rec
    done_result = ((done_rec.get("responseData") or {}).get("result") or {})
    dones = done_result.get("todos") or done_result.get("items") or done_result.get("records") or []
    done_check = {"count": done_result.get("count"), "len": len(dones),
                  "dataReady": done_result.get("dataReady"), "notice": done_result.get("notice"),
                  "items": [brief_todo(t) for t in dones[:5]],
                  "allHaveHexInstId": all(bool(HEX32.match(str(t.get("instId") or ""))) for t in dones) if dones else None}
    out["doneCheck"] = done_check
    log(f"done.list count={done_check['count']} len={len(dones)} allHexInstId={done_check['allHaveHexInstId']}")

    # 3) inst.detail 用 todo 第一条 hex instId
    first = todos[0] if todos else None
    if first and first.get("instId"):
        inst_rec = fe.invoke_action("reg-inst", "workflow.inst.detail",
                                    {"instId": first["instId"]}, token, client_id, tenant)
        out["sections"]["instDetail"] = inst_rec
        ir = ((inst_rec.get("responseData") or {}).get("result") or {})
        out["instCheck"] = {"instId": first["instId"], "http": inst_rec.get("http"),
                            "status": ir.get("status"), "dataReady": ir.get("dataReady"),
                            "instance": fe.slim(ir.get("instance"), 700),
                            "sourceRefsCount": len(ir.get("sourceRefs") or [])}
        log(f"inst.detail {first['instId'][:12]}… http={inst_rec.get('http')} "
            f"status={ir.get('status')} dataReady={ir.get('dataReady')}")
    else:
        out["instCheck"] = {"skipped": "no todo with instId"}
        log("inst.detail skipped: no todo instId")

    # 4) 链式 run
    prompt = "我待办里挑一条最紧急的做预审并生成审批摘要"
    run = fe.create_run("reg-chain", prompt, "auto", token, client_id)
    out["chainRunCreate"] = run
    run_code = run.get("runCode")
    if run_code:
        http_v, view = fe.wait_terminal(run_code, token, client_id, 150)
        out["chainRunFinalHttp"] = http_v
        out["chainRunView"] = fe.slim(view, 9000)
        sse = sse_full(run_code, token, client_id, 50)
        out["chainSse"] = sse
        # 步骤级摘要
        step_events = {}
        resolved_events = []
        for e in sse["events"]:
            p = e.get("payload") or {}
            et = e["event"]
            sid = p.get("stepId")
            if et == "chain.resolved":
                resolved_events.append({"stepId": sid, "resolved": p.get("resolved"),
                                        "at": p.get("at")})
            if et in ("tool.started", "tool.completed") and sid:
                slot = step_events.setdefault(sid, {})
                slot[et] = {"capabilityId": p.get("capabilityId"), "args": p.get("args"),
                            "result": fe.slim(p.get("result"), 2500), "status": p.get("status"),
                            "error": p.get("error"), "at": p.get("at")}
        out["chainResolvedEvents"] = resolved_events
        out["chainStepEvents"] = step_events
        # DB 权威步骤
        out["chainDbSteps"] = db_run_steps(run_code)
        status = (view or {}).get("status") if isinstance(view, dict) else None
        err = (view or {}).get("error") if isinstance(view, dict) else None
        log(f"CHAIN run={run_code} final={status} error={json.dumps(err, ensure_ascii=False)[:400] if err else None}")
        log(f"CHAIN SSE seq: {' -> '.join(sse['sequence'])}")
        for r in resolved_events:
            log(f"  chain.resolved {r['stepId']}: {json.dumps(r['resolved'], ensure_ascii=False)[:500]}")
        for sid, slot in sorted(step_events.items()):
            st = slot.get("tool.started") or {}
            cp = slot.get("tool.completed") or {}
            log(f"  STEP {sid} {st.get('capabilityId')} startedArgs={json.dumps(st.get('args'), ensure_ascii=False)[:300]}")
            if cp:
                log(f"    completed status={cp.get('status')} error={json.dumps(cp.get('error'), ensure_ascii=False)[:300] if cp.get('error') else None}")

    out["finishedAt"] = time.strftime("%Y-%m-%d %H:%M:%S")
    (EVID / "F_regression_chain.json").write_text(
        json.dumps(out, ensure_ascii=False, indent=2, default=str), encoding="utf-8")
    (EVID / "F_regression_chain.log").write_text("\n".join(LOG), encoding="utf-8")
    log("written F_regression_chain.json/.log")
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Exception as e:  # noqa: BLE001
        import traceback
        (EVID / "F_regression_chain.json").write_text(json.dumps(
            {"fatal": f"{type(e).__name__}: {e}", "traceback": traceback.format_exc()[-3000:]},
            ensure_ascii=False, indent=2), encoding="utf-8")
        raise
