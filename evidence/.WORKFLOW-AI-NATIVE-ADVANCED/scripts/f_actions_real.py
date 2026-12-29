# -*- coding: utf-8 -*-
"""F 包补充：todo.list 为空时用只读 DB 关联取真实 ID，实测 inst.detail/task.brief/precheck；
并做 proc_inst_id vs inst_id 命名空间对比、models 探测、cancel 竞速。
只读写 F_http_e2e.json 证据文件与只读 SQL；不调用任何写 Action。
"""
import json
import sys
import time
from pathlib import Path

import psycopg2

sys.path.insert(0, str(Path(__file__).resolve().parent))
import f_e2e as fe  # noqa: E402

EVID = fe.EVID
PORT = fe.PORT

DSN = ("host=127.0.0.1 port=5432 dbname=postgres user=postgres password=1258zaq "
       "options='-c default_transaction_read_only=on'")


def db_pick():
    conn = psycopg2.connect(DSN)
    cur = conn.cursor()
    cur.execute("""
        select t.task_id, t.proc_inst_id, i.inst_id, t.task_name, i.form_id,
               t.definition_key, t.tenant_id
        from fe_wf_task t
        join fe_wf_inst_info i on i.taskid = t.task_id
        where t.del_flag='0' and t.status=0 and i.inst_id is not null
        order by t.id desc limit 1
    """)
    cols = [d[0] for d in cur.description]
    row = dict(zip(cols, cur.fetchone()))
    cur.execute("select count(*) from fe_wf_task where assignee='1' and tenant_id=0 "
                "and status in (0,1) and (del_flag=0 or del_flag is null)")
    assignee_cnt = cur.fetchone()[0]
    cur.execute("""select count(*) from fe_wf_task t
                   join fe_wf_step_sign_user s on s.task_id=t.task_id
                   where s.user_id='1' and t.status in (0,1)
                     and (t.del_flag=0 or t.del_flag is null)""")
    bridge_cnt = cur.fetchone()[0]
    cur.execute("select count(*) from fe_wf_step_sign_user where user_id='1'")
    sign_rows = cur.fetchone()[0]
    cur.close()
    conn.close()
    return row, {"todoSqlAssigneeAdminCount": assignee_cnt,
                 "bridgeJoinAdminTaskCount": bridge_cnt,
                 "signUserRowsAdmin": sign_rows,
                 "note": "WorkflowTodoCapability 仅按 fe_wf_task.assignee=userId 过滤；"
                         "真实待办 assignee 多为 NULL，参与人在桥表 fe_wf_step_sign_user(user_id varchar)。"}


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
        print("login failed", lr)
        return 2
    fe.log("SUPPLEMENT login ok")

    row, scope = db_pick()
    fe.log(f"DB picked real pair: task={row['task_id']} procInst={row['proc_inst_id']} inst={row['inst_id']}")
    out = {"picked": row, "dbScopeCheck": scope, "calls": {}}

    # 1) inst.detail 用 fe_wf_inst_info.inst_id（32hex，主路径）
    out["calls"]["inst.detail.hexInstId"] = fe.invoke_action(
        "insthex", "workflow.inst.detail", {"instId": row["inst_id"]}, token, client_id, tenant)

    # 2) inst.detail 用 fe_wf_task.proc_inst_id（数字，验证命名空间是否互通）
    out["calls"]["inst.detail.numericProcInstId"] = fe.invoke_action(
        "instnum", "workflow.inst.detail", {"instId": str(row["proc_inst_id"])}, token, client_id, tenant)

    # 3) task.brief 真实 taskId
    out["calls"]["task.brief.realTaskId"] = fe.invoke_action(
        "brief2", "workflow.task.brief", {"taskId": str(row["task_id"])}, token, client_id, tenant)

    # 4) precheck 真实标题 + 空 formData（诚实 INCOMPLETE）
    out["calls"]["precheck.realTitleEmptyForm"] = fe.invoke_action(
        "pre2", "workflow.precheck",
        {"title": row["task_name"] or "真实待办预审", "formData": {}}, token, client_id, tenant)

    # 5) precheck 带 amount=10000（只读规则计算，观察阈值/路由口径）
    out["calls"]["precheck.amount10000"] = fe.invoke_action(
        "pre3", "workflow.precheck",
        {"title": row["task_name"] or "真实待办预审", "formData": {"amount": 10000}},
        token, client_id, tenant)

    # 6) models 探测（best effort，不打印密钥）
    models = {}
    for path in ("/workai/models", "/workai/assistant/models", "/workai/assistant/providers"):
        r = fe.http_request("GET", path, token, client_id, timeout=20)
        p = r.get("payload")
        models[path] = {"http": r.get("http"),
                        "outerCode": p.get("code") if isinstance(p, dict) else None,
                        "outerMsg": (p.get("msg") if isinstance(p, dict) else None),
                        "dataSlim": fe.slim(p.get("data"), 1200) if isinstance(p, dict) else None}
        fe.log(f"MODELS {path} http={r.get('http')} code={models[path]['outerCode']}")
    out["modelsProbe"] = models

    # 7) cancel 竞速：创建后立即取消（不 sleep），重复 2 次
    races = []
    for i in range(2):
        cr = fe.create_run(f"cancelrace{i}", "我的待办", "auto", token, client_id)
        rec = {"runCode": cr.get("runCode"), "createHttp": cr.get("http")}
        if cr.get("runCode"):
            c = fe.http_request("POST", f"/workai/assistant/runs/{cr['runCode']}/cancel",
                                token, client_id, {"reason": "F cancel race probe"}, timeout=20)
            rec["cancelHttp"] = c.get("http")
            p = c.get("payload")
            rec["outerCode"] = p.get("code") if isinstance(p, dict) else None
            rec["outerMsg"] = (p.get("msg") or "")[:300] if isinstance(p, dict) else None
            if isinstance(p, dict) and isinstance(p.get("data"), dict):
                rec["cancelDataStatus"] = p["data"].get("status")
            _, view = fe.wait_terminal(cr["runCode"], token, client_id, 15)
            rec["finalStatus"] = (view or {}).get("status") if isinstance(view, dict) else None
        races.append(rec)
        fe.log(f"CANCEL RACE {i}: {json.dumps(rec, ensure_ascii=False)[:400]}")
    out["cancelRaceRetries"] = races

    # 合并进主证据 JSON
    main_path = EVID / "F_http_e2e.json"
    main = json.loads(main_path.read_text(encoding="utf-8"))
    main["actionsRealIds"] = out
    main["supplementFinishedAt"] = time.strftime("%Y-%m-%d %H:%M:%S")
    main_path.write_text(json.dumps(main, ensure_ascii=False, indent=2, default=str), encoding="utf-8")
    with (EVID / "F_http_e2e.log").open("a", encoding="utf-8") as f:
        f.write("\n===== SUPPLEMENT (real ids / models / cancel race) =====\n")
        f.write("\n".join(fe.LOG_LINES) + "\n")
    print("merged into F_http_e2e.json")
    return 0


if __name__ == "__main__":
    sys.exit(main())
