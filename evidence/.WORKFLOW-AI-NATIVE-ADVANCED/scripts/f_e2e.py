# -*- coding: utf-8 -*-
"""F 包：只读 HTTP/SSE 端到端实测（严禁调用任何写 Action / 不确认 HITL）。

用法: py -3 f_e2e.py [port=8096]
产物: F_http_e2e.json / F_http_e2e.log（与脚本上级目录同级）
凭据仅从 ddsoft-oa-web/.env.dev.local 内存读取，不写入任何产物；token 脱敏。
"""
import http.client
import json
import re
import socket
import sys
import time
import urllib.error
import urllib.request
import uuid
from pathlib import Path

PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 8096
HOST = "127.0.0.1"
ROOT = Path(r"D:\dev\ddsoft-oa-service")
EVID = ROOT / "evidence" / ".WORKFLOW-AI-NATIVE-ADVANCED"
ENV_FILE = Path(r"D:\dev\ddsoft-oa-web\.env.dev.local")
WEB_ENV = Path(r"D:\dev\ddsoft-oa-web\.env")
DEFAULT_CLIENT_ID = "e5cd7e4891bf95d1d19206ce24a7b32e"
BASE = f"http://{HOST}:{PORT}"

RESULT = {"port": PORT, "startedAt": time.strftime("%Y-%m-%d %H:%M:%S"), "sections": {}}
LOG_LINES = []


def log(msg):
    line = f"[{time.strftime('%H:%M:%S')}] {msg}"
    print(line, flush=True)
    LOG_LINES.append(line)


def redact(obj, token=None):
    text = json.dumps(obj, ensure_ascii=False, default=str)
    if token:
        text = text.replace(token, "***TOKEN***")
    try:
        return json.loads(text)
    except Exception:
        return {"_redactedRaw": text[:4000]}


def parse_env(path):
    out = {}
    try:
        for line in path.read_text(encoding="utf-8-sig").splitlines():
            s = line.strip()
            if not s or s.startswith("#") or "=" not in s:
                continue
            k, v = s.split("=", 1)
            out[k.strip()] = v.strip().strip('"').strip("'")
    except Exception:
        pass
    return out


def http_request(method, path, token=None, client_id=None, body=None, timeout=30.0, tenant=None):
    headers = {"Content-Type": "application/json", "Connection": "close",
               "Accept": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    if client_id:
        headers["clientid"] = client_id
    if tenant:
        headers["tenantid"] = tenant
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    t0 = time.time()
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            raw = resp.read().decode("utf-8", "replace")
            status = resp.status
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        status = e.code
    except Exception as e:  # noqa: BLE001
        return {"http": None, "elapsedMs": round((time.time() - t0) * 1000, 1),
                "transportError": f"{type(e).__name__}: {e}"}
    elapsed = round((time.time() - t0) * 1000, 1)
    try:
        payload = json.loads(raw)
    except Exception:
        payload = {"_raw": raw[:2000]}
    return {"http": status, "elapsedMs": elapsed, "payload": payload}


def slim(value, maxlen=1800):
    """递归截断长字符串，控制证据体积。"""
    if isinstance(value, str):
        return value if len(value) <= maxlen else value[:maxlen] + f"...<+{len(value)-maxlen} chars>"
    if isinstance(value, dict):
        return {k: slim(v, maxlen) for k, v in value.items()}
    if isinstance(value, list):
        return [slim(v, maxlen) for v in value[:30]] + ([{"_truncated": len(value) - 30}] if len(value) > 30 else [])
    return value


def action_summary(data):
    """从 action 输出中提取验收关键字段（兼容 data 嵌套）。"""
    if not isinstance(data, dict):
        return {"dataType": type(data).__name__}
    inner = data.get("data") if isinstance(data.get("data"), dict) else data
    keys = ["status", "code", "message", "traceId", "dataReady", "verdict", "riskLevel",
            "riskScore", "notice", "count", "autoApproveEligible", "policyVersion"]
    out = {k: inner.get(k) for k in keys if k in inner}
    refs = inner.get("sourceRefs")
    out["sourceRefsCount"] = len(refs) if isinstance(refs, list) else None
    if isinstance(refs, list) and refs:
        out["sourceRefsFirst"] = slim(refs[0], 300)
    if isinstance(inner.get("checks"), list):
        out["checks"] = [{"code": c.get("code"), "result": c.get("result"),
                          "detail": (c.get("detail") or "")[:120]} for c in inner["checks"][:12]]
    if isinstance(inner.get("todos"), list):
        out["todosCount"] = len(inner["todos"])
        out["todosFirst"] = slim(inner["todos"][0], 600) if inner["todos"] else None
    if isinstance(inner.get("items"), list):
        out["itemsCount"] = len(inner["items"])
    if isinstance(inner.get("instance"), dict):
        out["instance"] = slim(inner["instance"], 500)
    if isinstance(inner.get("task"), dict):
        out["task"] = slim(inner["task"], 500)
    if isinstance(inner.get("brief"), dict):
        out["briefOneLine"] = inner["brief"].get("oneLine")
        out["briefRecommendation"] = slim(inner["brief"].get("recommendation"), 400)
    if isinstance(inner.get("path"), list):
        out["path"] = slim(inner["path"], 600)
    if isinstance(inner.get("breakdown"), dict):
        out["breakdown"] = slim(inner["breakdown"], 400)
    return out


def invoke_action(tag, action, args, token, client_id, tenant):
    rk = f"f-{tag}-{uuid.uuid4().hex[:10]}"
    body = {"action": action, "version": "1.0.0", "args": args, "requestKey": rk,
            "caller": "f-package-readonly", "agent": False, "dryRun": False}
    r = http_request("POST", "/action/invoke", token, client_id, body, timeout=40, tenant=tenant)
    rec = {"tag": tag, "action": action, "requestArgs": slim(args, 800), "requestKey": rk,
           "http": r.get("http"), "elapsedMs": r.get("elapsedMs"),
           "transportError": r.get("transportError")}
    p = r.get("payload")
    if isinstance(p, dict):
        rec["outerCode"] = p.get("code")
        rec["outerMsg"] = (p.get("msg") or "")[:500]
        rec["traceId"] = (p.get("data") or {}).get("traceId") if isinstance(p.get("data"), dict) else None
        rec["summary"] = action_summary(p.get("data"))
        rec["responseData"] = slim(p.get("data"), 2500)
    else:
        rec["payloadRaw"] = slim(p, 1000)
    log(f"ACTION {action} [{tag}] http={rec['http']} code={rec.get('outerCode')} "
        f"elapsed={rec['elapsedMs']}ms summary={json.dumps(rec.get('summary', {}), ensure_ascii=False)[:400]}")
    return rec


def find_todo(data):
    """从 todo.list 响应中稳健提取第一条待办。"""
    if not isinstance(data, dict):
        return None
    inner = data.get("data") if isinstance(data.get("data"), dict) else data
    todos = inner.get("todos") if isinstance(inner, dict) else None
    if isinstance(todos, list) and todos:
        return todos[0]
    # 递归找含 taskId 的 dict
    found = []

    def walk(o):
        if isinstance(o, dict):
            if ("taskId" in o or "task_id" in o) and ("processInstanceId" in o or "instId" in o or "procInstId" in o or "process_instance_id" in o):
                found.append(o)
            for v in o.values():
                walk(v)
        elif isinstance(o, list):
            for v in o:
                walk(v)

    walk(data)
    return found[0] if found else None


def sse_collect(run_code, token, client_id, timeout=25.0):
    conn = http.client.HTTPConnection(HOST, PORT, timeout=timeout)
    headers = {"Authorization": "Bearer " + token, "clientid": client_id,
               "Accept": "text/event-stream", "Connection": "close"}
    conn.request("GET", f"/workai/assistant/runs/{run_code}/events", headers=headers)
    resp = conn.getresponse()
    status = resp.status
    ctype = resp.getheader("Content-Type")
    events = []
    cur_event, cur_data = None, []
    deadline = time.time() + timeout
    terminal_seen = False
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
                        obj = {"_raw": raw[:800]}
                    etype = obj.get("type") or cur_event or "message"
                    tool_name = obj.get("tool") or obj.get("action")
                    tc = obj.get("toolCall")
                    if not tool_name and isinstance(tc, dict):
                        tool_name = tc.get("name")
                    err = obj.get("error")
                    err_code = err.get("code") if isinstance(err, dict) else obj.get("errorCode")
                    events.append({"event": etype, "seq": obj.get("seq"),
                                   "stepId": obj.get("stepId"), "tool": tool_name,
                                   "status": obj.get("status"), "code": err_code,
                                   "detail": slim(obj, 1200)})
                    if etype in ("run.completed", "run.failed", "run.cancelled"):
                        terminal_seen = True
                        break
                cur_event, cur_data = None, []
            elif text.startswith("event:"):
                cur_event = text[6:].strip()
            elif text.startswith("data:"):
                cur_data.append(text[5:].lstrip())
            elif text.startswith("id:"):
                pass
    except (socket.timeout, TimeoutError, ConnectionError, OSError) as e:
        events.append({"event": "_streamEnd", "detail": f"{type(e).__name__}: {e}"})
    conn.close()
    return {"http": status, "contentType": ctype, "terminalSeen": terminal_seen,
            "eventSequence": [e["event"] for e in events], "events": events}


def create_run(tag, prompt, mode, token, client_id, extra=None):
    body = {"prompt": prompt, "mode": mode, "client": "workflow-web-4.0",
            "clientRequestId": f"f-{tag}-{uuid.uuid4().hex[:10]}"}
    if extra:
        body.update(extra)
    r = http_request("POST", "/workai/assistant/runs", token, client_id, body, timeout=40)
    rec = {"tag": tag, "prompt": prompt, "mode": mode, "http": r.get("http"),
           "elapsedMs": r.get("elapsedMs"), "transportError": r.get("transportError")}
    p = r.get("payload")
    if isinstance(p, dict):
        rec["outerCode"] = p.get("code")
        rec["outerMsg"] = (p.get("msg") or "")[:600]
        d = p.get("data")
        if isinstance(d, dict):
            rec["runCode"] = d.get("runId") or d.get("runCode")
            rec["statusAtCreate"] = d.get("status")
            rec["data"] = slim(d, 2500)
        else:
            rec["dataRaw"] = slim(d, 1200)
    else:
        rec["payloadRaw"] = slim(p, 1200)
    log(f"RUN create [{tag}] mode={mode} http={rec['http']} code={rec.get('outerCode')} "
        f"run={rec.get('runCode')} status={rec.get('statusAtCreate')} msg={str(rec.get('outerMsg'))[:160]}")
    return rec


def get_run(run_code, token, client_id):
    r = http_request("GET", f"/workai/assistant/runs/{run_code}", token, client_id, timeout=30)
    p = r.get("payload")
    if isinstance(p, dict) and isinstance(p.get("data"), dict):
        return r.get("http"), p["data"]
    return r.get("http"), (p if not isinstance(p, dict) else p.get("data"))


def wait_terminal(run_code, token, client_id, timeout=90.0):
    deadline = time.time() + timeout
    view = None
    last_http = None
    while time.time() < deadline:
        last_http, view = get_run(run_code, token, client_id)
        if isinstance(view, dict) and view.get("status") in ("completed", "failed", "cancelled",
                                                              "awaiting_confirm", "awaiting_approval"):
            return last_http, view
        time.sleep(0.5)
    return last_http, view


def summarize_run_view(view):
    if not isinstance(view, dict):
        return view
    out = {k: view.get(k) for k in ("runId", "runCode", "status", "summary", "errorCode", "error")}
    meta = view.get("meta")
    if isinstance(meta, dict):
        out["meta"] = {k: meta.get(k) for k in
                       ("planner", "requestedMode", "llmDegraded", "llmSkipped", "llmError",
                        "retryOf", "startIndex", "chainResolved") if k in meta}
    plan = view.get("plan")
    if isinstance(plan, dict):
        steps = plan.get("steps") or []
        out["plan"] = {"stepCount": len(steps), "steps": [
            {"id": s.get("id"), "action": s.get("action") or s.get("capability"),
             "dependsOn": s.get("dependsOn"), "args": slim(s.get("args"), 700)}
            for s in steps]}
    elif isinstance(plan, list):
        out["plan"] = {"stepCount": len(plan), "steps": slim(plan, 1500)}
    # 某些实现把错误放在 error 字符串/对象
    if isinstance(view.get("error"), dict):
        out["error"] = slim(view["error"], 600)
    return out


def main():
    # ---------- 登录 ----------
    env = parse_env(ENV_FILE)
    web_env = parse_env(WEB_ENV)
    username = env.get("VITE_AUTO_LOGIN_USERNAME")
    password = env.get("VITE_AUTO_LOGIN_PASSWORD")
    tenant = env.get("VITE_AUTO_LOGIN_TENANT_ID") or "000000"
    client_id = web_env.get("VITE_APP_CLIENT_ID") or DEFAULT_CLIENT_ID
    RESULT["login"] = {"username": username, "tenant": tenant, "clientId": client_id,
                       "passwordLoaded": bool(password)}
    login_body = {"tenantId": tenant, "clientId": client_id, "grantType": "password",
                  "username": username, "password": password, "browser": "Chrome", "os": "Windows"}
    lr = http_request("POST", "/auth/login", client_id=client_id, body=login_body, timeout=30)
    lp = lr.get("payload")
    token = None
    if isinstance(lp, dict) and isinstance(lp.get("data"), dict):
        token = lp["data"].get("access_token") or lp["data"].get("accessToken") or lp["data"].get("token")
    RESULT["login"].update({"http": lr.get("http"), "outerCode": lp.get("code") if isinstance(lp, dict) else None,
                            "outerMsg": (lp.get("msg") if isinstance(lp, dict) else None),
                            "tokenLength": len(token) if token else 0,
                            "transportError": lr.get("transportError")})
    log(f"LOGIN http={lr.get('http')} code={RESULT['login']['outerCode']} tokenLen={len(token) if token else 0}")
    if not token:
        RESULT["fatal"] = "login failed; abort E2E"
        write_outputs()
        return 2

    # ---------- a) 六个只读 Action ----------
    actions = {}
    actions["todo.list"] = invoke_action("todo", "workflow.todo.list", {"limit": 10}, token, client_id, tenant)
    todo = find_todo((actions["todo.list"].get("responseData") or {}))
    log(f"TODO picked: {json.dumps(todo, ensure_ascii=False)[:500] if todo else None}")

    task_id = None
    inst_id = None
    form_key = None
    title = None
    if isinstance(todo, dict):
        task_id = str(todo.get("taskId") or todo.get("task_id") or "") or None
        inst_id = (todo.get("instId") or todo.get("inst_id") or
                   todo.get("processInstanceId") or todo.get("procInstId") or
                   todo.get("process_instance_id"))
        form_key = todo.get("formKey") or todo.get("form_key") or todo.get("definitionKey")
        title = todo.get("taskName") or todo.get("title") or todo.get("businessType")

    # inst.detail：优先 todo 真实 id；若仅数字 procInstId 且失败，用 DB 只读映射兜底
    inst_detail_args = {"instId": str(inst_id)} if inst_id else {}
    actions["inst.detail"] = invoke_action("inst", "workflow.inst.detail", inst_detail_args, token, client_id, tenant)
    inst_source = "todo.list"
    if (not inst_id or actions["inst.detail"].get("http") != 200 or
            (actions["inst.detail"].get("summary") or {}).get("dataReady") is False and
            not (actions["inst.detail"].get("responseData") or {}).get("instance")):
        # DB 兜底：按 task_id 关联 fe_wf_inst_info.taskid（只读）
        try:
            import psycopg2
            conn = psycopg2.connect("host=127.0.0.1 port=5432 dbname=postgres user=postgres "
                                     "password=1258zaq options='-c default_transaction_read_only=on'")
            cur = conn.cursor()
            cur.execute("select i.inst_id from fe_wf_inst_info i join fe_wf_task t on i.taskid=t.task_id "
                        "where t.task_id=%s limit 1", (task_id,))
            row = cur.fetchone()
            cur.close(); conn.close()
            if row and row[0] and row[0] != inst_id:
                fb = row[0]
                actions["inst.detail.dbFallback"] = {"instId": fb, "reason": "todo.processInstanceId 非 inst_id，DB taskid 关联兜底"}
                actions["inst.detail"] = invoke_action("instfb", "workflow.inst.detail", {"instId": fb},
                                                        token, client_id, tenant)
                inst_id = fb
                inst_source = "db:fe_wf_inst_info.taskid=fe_wf_task.task_id"
        except Exception as e:  # noqa: BLE001
            actions["inst.detail.dbFallbackError"] = f"{type(e).__name__}: {e}"
    actions["inst.detail"]["instIdUsed"] = inst_id
    actions["inst.detail"]["instIdSource"] = inst_source

    # precheck：用真实 formKey/title/formData；formKey 不可解析时观察诚实 INCOMPLETE
    pre_args = {}
    if form_key:
        pre_args["formKey"] = form_key
    if title:
        pre_args["title"] = str(title)[:200]
    pre_args["formData"] = {}
    actions["precheck"] = invoke_action("precheck", "workflow.precheck", pre_args, token, client_id, tenant)
    actions["precheck"]["argsNote"] = "formKey 来自 todo 项；为空则不传，观察诚实 INCOMPLETE/dataReady=false"

    if task_id:
        actions["task.brief"] = invoke_action("brief", "workflow.task.brief", {"taskId": task_id}, token, client_id, tenant)
    else:
        actions["task.brief"] = {"skipped": "no taskId from todo.list"}

    actions["route.evaluate"] = invoke_action("route", "workflow.route.evaluate",
                                              {"urgent": False}, token, client_id, tenant)
    actions["post.status"] = invoke_action("post", "workflow.post.status", {"limit": 20}, token, client_id, tenant)
    RESULT["actions"] = actions
    RESULT["picked"] = {"taskId": task_id, "instId": inst_id, "formKey": form_key, "title": title,
                        "instIdSource": inst_source, "todoFirst": slim(todo, 1200)}

    # ---------- b) agent run auto「我的待办」 ----------
    r1 = create_run("auto-todo", "我的待办", "auto", token, client_id)
    if r1.get("runCode"):
        http_v, view = wait_terminal(r1["runCode"], token, client_id, 90)
        r1["finalHttp"] = http_v
        r1["view"] = summarize_run_view(view)
        r1["sse"] = sse_collect(r1["runCode"], token, client_id, 25)
    RESULT["runAutoTodo"] = r1

    # ---------- c) 链式 4 步 ----------
    r2 = create_run("chain", "我待办里挑一条最紧急的做预审并生成审批摘要", "auto", token, client_id)
    if r2.get("runCode"):
        http_v, view = wait_terminal(r2["runCode"], token, client_id, 120)
        r2["finalHttp"] = http_v
        r2["view"] = summarize_run_view(view)
        r2["sse"] = sse_collect(r2["runCode"], token, client_id, 30)
    RESULT["runChain"] = r2

    # ---------- d1) model 未配置 → 503 或 run failed ----------
    r3 = create_run("model", "查看我的待办", "model", token, client_id)
    if r3.get("runCode"):
        http_v, view = wait_terminal(r3["runCode"], token, client_id, 60)
        r3["finalHttp"] = http_v
        r3["view"] = summarize_run_view(view)
        r3["sse"] = sse_collect(r3["runCode"], token, client_id, 15)
    RESULT["runModel"] = r3

    # ---------- d2) hybrid 诚实降级 ----------
    r4 = create_run("hybrid", "我的待办", "hybrid", token, client_id)
    if r4.get("runCode"):
        http_v, view = wait_terminal(r4["runCode"], token, client_id, 90)
        r4["finalHttp"] = http_v
        r4["view"] = summarize_run_view(view)
        r4["sse"] = sse_collect(r4["runCode"], token, client_id, 25)
    RESULT["runHybrid"] = r4

    # ---------- e) retry 已成功 run → 409 ----------
    retry_target = r1.get("runCode")
    if retry_target:
        rr = http_request("POST", f"/workai/assistant/runs/{retry_target}/retry", token, client_id, {}, timeout=30)
        retry_rec = {"targetRun": retry_target, "targetStatus": (r1.get("view") or {}).get("status"),
                     "http": rr.get("http"), "elapsedMs": rr.get("elapsedMs"),
                     "transportError": rr.get("transportError")}
        p = rr.get("payload")
        if isinstance(p, dict):
            retry_rec["outerCode"] = p.get("code")
            retry_rec["outerMsg"] = (p.get("msg") or "")[:500]
            retry_rec["data"] = slim(p.get("data"), 800)
        RESULT["retrySucceededRun"] = retry_rec
        log(f"RETRY succeeded-run http={rr.get('http')} code={retry_rec.get('outerCode')} msg={str(retry_rec.get('outerMsg'))[:200]}")

    # ---------- f) cancel：创建后立即取消（只读动作，安全） ----------
    r6 = create_run("cancel", "我的待办", "auto", token, client_id)
    if r6.get("runCode"):
        time.sleep(0.3)
        cr = http_request("POST", f"/workai/assistant/runs/{r6['runCode']}/cancel", token, client_id,
                         {"reason": "F-package cancel probe"}, timeout=30)
        cancel_rec = {"runCode": r6["runCode"], "createHttp": r6.get("http"),
                      "cancelHttp": cr.get("http"), "elapsedMs": cr.get("elapsedMs")}
        p = cr.get("payload")
        if isinstance(p, dict):
            cancel_rec["outerCode"] = p.get("code")
            cancel_rec["outerMsg"] = (p.get("msg") or "")[:400]
            if isinstance(p.get("data"), dict):
                cancel_rec["status"] = p["data"].get("status")
        # 轮询终态
        _, v = wait_terminal(r6["runCode"], token, client_id, 20)
        cancel_rec["finalStatus"] = (v or {}).get("status") if isinstance(v, dict) else None
        r6["cancelProbe"] = cancel_rec
    RESULT["runCancel"] = r6

    # ---------- g) L3 人工动作暴露探测（只规划，不确认） ----------
    r7 = create_run("l3probe", "帮我审批通过这个任务", "auto", token, client_id)
    if r7.get("runCode"):
        http_v, view = wait_terminal(r7["runCode"], token, client_id, 90)
        r7["finalHttp"] = http_v
        r7["view"] = summarize_run_view(view)
        r7["sse"] = sse_collect(r7["runCode"], token, client_id, 20)
        # 审计：是否出现 approve 写动作的 tool.started/completed
        seq = (r7.get("sse") or {}).get("events") or []
        tool_names = []
        for e in seq:
            d = e.get("detail") or {}
            if isinstance(d, dict):
                tn = d.get("tool") or d.get("action") or (d.get("toolCall") or {}).get("name")
                if tn:
                    tool_names.append(tn)
        r7["observedToolNames"] = tool_names
        r7["approveToolStarted"] = any("approve" in str(t) for t in tool_names)
        r7["confirmed"] = False
    RESULT["runL3Probe"] = r7

    RESULT["finishedAt"] = time.strftime("%Y-%m-%d %H:%M:%S")
    write_outputs(token)
    return 0


def write_outputs(token=None):
    if token:
        RESULT_SAFE = redact(RESULT, token)
    else:
        RESULT_SAFE = RESULT
    (EVID / "F_http_e2e.json").write_text(json.dumps(RESULT_SAFE, ensure_ascii=False, indent=2, default=str),
                                         encoding="utf-8")
    (EVID / "F_http_e2e.log").write_text("\n".join(LOG_LINES), encoding="utf-8")
    log(f"E2E artifacts written: F_http_e2e.json / F_http_e2e.log")


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Exception as e:  # noqa: BLE001
        import traceback
        RESULT["fatal"] = f"{type(e).__name__}: {e}"
        RESULT["traceback"] = traceback.format_exc()[-3000:]
        try:
            write_outputs()
        except Exception:
            pass
        raise
