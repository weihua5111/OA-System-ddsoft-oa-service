#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""W9 缺陷修复的运行时复验（真实 HTTP + psql 回读）。

覆盖（对运行中的 8083 服务真实执行）：
  1. EvalOps 网关拒绝不再 500：注册 AGENT 套件（引用不存在版本 collab.task.create@9.9.9），
     POST /evalops/suites/{code}/run 必须 HTTP 200 + code 200 + data.status=FAILED +
     failures[0].reasonCode=EXECUTION_ERROR，且 psql 回读 sys_eval_run 存在该 run 行；
  2. collab.task.delete 递归 CTE 不再报 column s.tenant_id does not exist：
     DELETE /oa/task/delete/{id} 删除本轮自建父子任务，psql 回读 collab_task.del_flag=1；
  3. form.design.delete 逻辑删除真正落库：本轮经 /admin/formDesign/formSave 新建表单，
     走 /action/invoke L4 双人复核确认后执行 form.design.delete，psql 回读 form_design.del_flag=1；
  4. 显式 version 命中 spec 契约：GET /action/manifest/collab.task.create?version=1.0.0 返回契约，
     ?version=9.9.9 拒绝并带 ACTION_VERSION_NOT_FOUND。

其余 2 项由既有脚本复验：confirm 过期 ESCALATED 见 live_d10302_e2e.py，
数字员工 rollback 清空 previous_* 见 live_d10801_lifecycle.py。

产物：evidence/W0-GATE/w9-runtime/w9_runtime_report.json
用法：py scripts/ai-native/live_w9_runtime.py
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import live_d1_common as C  # noqa: E402

SFX = C.new_suffix()
RUN_ID = C.new_run_id()
OUT_DIR = C.ROOT / "evidence" / "W0-GATE" / "w9-runtime"


def slim(r: dict) -> dict:
    # C.slim 接收完整响应字典（含 http/code/msg/data），返回脱敏且截断的响应摘要
    return C.slim(r, max_chars=600)


def main() -> int:
    TOK = C.login_admin()
    steps: list[dict] = []
    assertions: dict[str, bool] = {}

    def rec(name: str, req: str, r: dict) -> dict:
        steps.append({"step": name, "request": req, "response": slim(r)})
        return r

    # ---------- 4) 显式 version 命中 spec 契约 / 不存在版本仍拒绝（先做，无副作用）
    m_ok = rec("manifest_explicit_version_spec", "GET /action/manifest/collab.task.create?version=1.0.0",
               C.get("/action/manifest/collab.task.create?version=1.0.0", token=TOK))
    d_ok = m_ok.get("data") if isinstance(m_ok.get("data"), dict) else {}
    assertions["manifest_explicit_version_returns_spec_contract"] = (
        C.ok(m_ok) and d_ok.get("action") == "collab.task.create" and str(d_ok.get("version")) == "1.0.0")
    m_bad = rec("manifest_unknown_version_rejected", "GET /action/manifest/collab.task.create?version=9.9.9",
                C.get("/action/manifest/collab.task.create?version=9.9.9", token=TOK))
    assertions["manifest_unknown_version_rejected"] = (
        C.rejected(m_bad) and "ACTION_VERSION_NOT_FOUND" in str(m_bad.get("msg") or ""))

    # ---------- 1) EvalOps：网关拒绝 → 结构化 FAILED run，不再 500
    suite = "w9-runtime-%s" % SFX
    ev_body = {"code": suite, "name": "W9 runtime action reject", "targetType": "AGENT",
               "targetVersion": "1.0.0", "threshold": 0.9,
               "cases": [{"id": "a1", "actionCode": "collab.task.create", "actionVersion": "9.9.9",
                          "args": {"title": "w9-eval-reject-%s" % SFX}, "expected": "ok"}]}
    ev_reg = rec("evalops_register_agent_suite", "POST /evalops/suites", C.post("/evalops/suites", ev_body, token=TOK))
    ev_run = rec("evalops_run_rejected_action_case", "POST /evalops/suites/%s/run" % suite,
                 C.post("/evalops/suites/%s/run" % suite, None, token=TOK))
    ev_data = ev_run.get("data") if isinstance(ev_run.get("data"), dict) else {}
    failures = ev_data.get("failures") if isinstance(ev_data.get("failures"), list) else []
    fail0 = failures[0] if failures and isinstance(failures[0], dict) else {}
    assertions["evalops_action_reject_returns_200_not_500"] = ev_run.get("http") == 200 and ev_run.get("code") == 200
    assertions["evalops_run_structured_failed"] = (
        ev_data.get("status") == "FAILED" and ev_data.get("gatePassed") is False
        and fail0.get("reasonCode") == "EXECUTION_ERROR"
        and ("ACTION_VERSION_NOT_FOUND" in str(fail0.get("detail"))
             or "ACTION_VERSION_NOT_FOUND" in str(fail0.get("actual"))))
    ev_db = C.psql_json("select coalesce(json_agg(t), '[]'::json) from ("
                        "select run_id, suite_code, status, gate_passed, "
                        "left(coalesce(failures_json::text,''), 300) as failures_head "
                        "from sys_eval_run where tenant_id='000000' and suite_code='%s' "
                        "order by run_id desc limit 1) t" % suite)
    rows = ev_db.get("rows") if isinstance(ev_db.get("rows"), list) else []
    row = rows[0] if rows else {}
    assertions["evalops_run_row_persisted_in_db"] = (
        bool(row) and row.get("status") == "FAILED"
        and "EXECUTION_ERROR" in str(row.get("failures_head") or ""))
    steps.append({"step": "evalops_db_readback", "request": "SELECT sys_eval_run suite=%s" % suite,
                  "response": {"http": 200 if ev_db.get("ok") else 500, "code": 200, "data": rows}})

    # ---------- 2) collab.task.delete：递归 CTE 不报 s.tenant_id，父子均 del_flag=1
    t_parent = rec("task_create_parent", "POST /oa/task/create",
                   C.post("/oa/task/create", {"title": "w9-del-parent-%s" % SFX, "description": "W9 runtime",
                                              "priority": 2}, token=TOK))
    pid = str(t_parent.get("data")) if str(t_parent.get("data")).isdigit() else None
    cid = None
    if pid:
        t_child = rec("task_create_child", "POST /oa/task/create",
                      C.post("/oa/task/create", {"title": "w9-del-child-%s" % SFX, "description": "W9 runtime",
                                                 "priority": 2, "parentId": int(pid)}, token=TOK))
        cid = str(t_child.get("data")) if str(t_child.get("data")).isdigit() else None
    td = rec("task_delete_parent", "DELETE /oa/task/delete/%s" % pid,
             C.call("DELETE", "/oa/task/delete/%s" % pid, None, token=TOK) if pid else
             {"http": 0, "code": None, "msg": "no task id"})
    assertions["task_delete_http_ok_no_s_tenant_id_error"] = (
        bool(pid) and C.ok(td) and "s.tenant_id" not in str(td.get("msg") or ""))
    ids_sql = ",".join(x for x in (pid, cid) if x)
    tk_db = C.psql_json("select coalesce(json_agg(t order by t.id), '[]'::json) from ("
                        "select id, del_flag, delete_by from collab_task where id in (%s)) t" % (ids_sql or "0"))
    tk_rows = tk_db.get("rows") if isinstance(tk_db.get("rows"), list) else []
    assertions["task_parent_and_child_soft_deleted_in_db"] = (
        len(tk_rows) >= 1 and all(int(r.get("del_flag", 0)) == 1 for r in tk_rows)
        and (cid is None or any(str(r.get("id")) == cid and int(r.get("del_flag", 0)) == 1 for r in tk_rows)))
    steps.append({"step": "task_db_readback", "request": "SELECT collab_task id in (%s)" % (ids_sql or "0"),
                  "response": {"http": 200 if tk_db.get("ok") else 500, "code": 200, "data": tk_rows}})

    # ---------- 3) form.design.delete：L4 双人复核后逻辑删除真落库
    fs = rec("form_design_create", "POST /admin/formDesign/formSave",
             C.post("/admin/formDesign/formSave",
                    {"formName": "w9-form-%s" % SFX, "formGroup": "w9-runtime", "description": "W9 runtime"},
                    token=TOK))
    fid = str(fs.get("data")) if str(fs.get("data")).isdigit() else None
    assertions["form_design_created_for_delete_test"] = bool(fid) and C.ok(fs)
    if fid:
        key_fd = "w9-%s-form-delete" % SFX
        fd_req = {"action": "form.design.delete", "args": {"id": fid}, "requestKey": key_fd,
                  "caller": "classic", "agent": False}
        fd_pending = rec("form_design_delete_pending", "POST /action/invoke form.design.delete (no confirm)",
                         C.post("/action/invoke", fd_req, token=TOK))
        pdata = fd_pending.get("data") if isinstance(fd_pending.get("data"), dict) else {}
        hitl, code = pdata.get("hitlId"), pdata.get("confirmCode")
        assertions["form_design_delete_creates_pending_card"] = (
            C.ok(fd_pending) and pdata.get("status") == "PENDING_CONFIRMATION" and hitl is not None)
        if hitl is not None:
            c1 = rec("form_design_delete_approve_1", "POST /action/hitl/%s/confirm approver=300" % hitl,
                     C.post("/action/hitl/%s/confirm" % hitl,
                            {"decision": "APPROVE", "approverId": 300, "dualReview": True}, token=TOK))
            c2 = rec("form_design_delete_approve_2", "POST /action/hitl/%s/confirm approver=301" % hitl,
                     C.post("/action/hitl/%s/confirm" % hitl,
                            {"decision": "APPROVE", "approverId": 301, "dualReview": True}, token=TOK))
            c2d = c2.get("data") if isinstance(c2.get("data"), dict) else {}
            assertions["form_design_delete_dual_review_approved"] = (
                C.ok(c2) and c2d.get("state") == "APPROVED")
            fd_done = rec("form_design_delete_execute", "POST /action/invoke form.design.delete (approved code)",
                          C.post("/action/invoke", dict(fd_req, confirmCode=code), token=TOK))
            fdd = fd_done.get("data") if isinstance(fd_done.get("data"), dict) else {}
            assertions["form_design_delete_invoke_success"] = C.ok(fd_done) and fdd.get("status") == "SUCCESS"
        else:
            assertions["form_design_delete_dual_review_approved"] = False
            assertions["form_design_delete_invoke_success"] = False
        fd_db = C.psql_json("select coalesce(json_agg(t), '[]'::json) from ("
                            "select form_id, del_flag, update_by from form_design where form_id=%s) t" % fid)
        fd_rows = fd_db.get("rows") if isinstance(fd_db.get("rows"), list) else []
        assertions["form_design_del_flag_1_in_db"] = (
            len(fd_rows) == 1 and int(fd_rows[0].get("del_flag", 0)) == 1)
        steps.append({"step": "form_design_db_readback", "request": "SELECT form_design form_id=%s" % fid,
                      "response": {"http": 200 if fd_db.get("ok") else 500, "code": 200, "data": fd_rows}})
    else:
        for k in ("form_design_delete_creates_pending_card", "form_design_delete_dual_review_approved",
                  "form_design_delete_invoke_success", "form_design_del_flag_1_in_db"):
            assertions[k] = False

    passed = all(bool(v) for v in assertions.values())
    report = {
        "task": "W9-RUNTIME",
        "runId": RUN_ID,
        "generatedAt": C.now(),
        "base": "127.0.0.1:8083",
        "script": "scripts/ai-native/live_w9_runtime.py",
        "status": "passed" if passed else "failed",
        "assertions": assertions,
        "steps": steps,
        "covers": [
            "evalops action-case rejection returns structured FAILED run (no 500) + sys_eval_run row",
            "collab.task.delete recursive CTE no s.tenant_id error + parent/child del_flag=1",
            "form.design.delete L4 dual review + form_design.del_flag=1 in DB",
            "explicit version manifest hits spec contract; unknown version rejected",
            "confirm expired ESCALATED -> covered by live_d10302_e2e.py",
            "digital employee rollback clears previous_* -> covered by live_d10801_lifecycle.py",
        ],
    }
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    out = OUT_DIR / "w9_runtime_report.json"
    out.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("[W9-RUNTIME] %s assertions=%s -> %s (%s)" % (
        RUN_ID, json.dumps(assertions, ensure_ascii=False), "PASS" if passed else "FAIL", out))
    return 0 if passed else 1


if __name__ == "__main__":
    raise SystemExit(main())
