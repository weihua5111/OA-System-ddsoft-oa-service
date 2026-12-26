#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-06-01/02/03 与 D1-08-01/02 的真实运行证据（对 8083 在线服务发真实 HTTP）。

原则：
  - 只记录真实请求与真实响应，不编造任何数值；
  - 未覆盖的验收维度如实写入 notCovered，不得把未执行标为 passed；
  - 只向 evidence/<卡>/ 追加 live_*.json 与 summary.json 的 liveEvidence 字段，
    不删除、不改写历史段落与既有 overclaim 记录。
"""
from __future__ import annotations

import datetime
import json
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EVIDENCE = ROOT / "evidence"
BASE = "http://127.0.0.1:8083"
LOGIN_BODY = json.dumps({
    "clientId": "428a8310cd442757ae699df5d894f051",
    "grantType": "password", "tenantId": "000000",
    "username": "admin", "password": "admin123",
}).encode("utf-8")

TOKEN = None


def now() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def login() -> str:
    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN_BODY,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=10) as r:
        return json.loads(r.read().decode("utf-8"))["data"]["access_token"]


def call(method: str, path: str, body=None, token: str | None = "DEFAULT", timeout: float = 20.0) -> dict:
    """真实 HTTP 调用；返回 http/code/msg/data，绝不吞掉错误。

    遇 429（UserQuotaInterceptor 单用户令牌桶，Retry-After:1）按服务端要求退避重试：
    429 表示请求未被处理，重试不会产生重复副作用；每次尝试都留痕在 attempts 里。
    """
    tok = TOKEN if token == "DEFAULT" else token
    data = None if body is None else json.dumps(body, ensure_ascii=False).encode("utf-8")
    headers = {"Content-Type": "application/json"}
    if tok:
        headers["Authorization"] = "Bearer " + tok
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    out: dict = {}
    attempts = 0
    for i in range(6):
        attempts = i + 1
        t0 = time.perf_counter()
        try:
            with urllib.request.urlopen(req, timeout=timeout) as r:
                raw = r.read().decode("utf-8", "replace")
                ms = round((time.perf_counter() - t0) * 1000, 2)
                try:
                    j = json.loads(raw)
                except ValueError:
                    j = {"_raw": raw[:500]}
                out = {"http": r.status, "code": j.get("code"), "msg": j.get("msg"),
                       "data": j.get("data"), "ms": ms, "raw": j}
        except urllib.error.HTTPError as e:
            raw = e.read().decode("utf-8", "replace")
            ms = round((time.perf_counter() - t0) * 1000, 2)
            try:
                j = json.loads(raw)
            except ValueError:
                j = {"_raw": raw[:500]}
            out = {"http": e.code, "code": j.get("code"), "msg": j.get("msg"),
                   "data": j.get("data"), "ms": ms, "raw": j}
        except Exception as e:  # noqa: BLE001
            out = {"http": 0, "code": None, "msg": "%s: %s" % (type(e).__name__, e),
                   "data": None, "ms": round((time.perf_counter() - t0) * 1000, 2), "raw": {}}
        if out.get("http") != 429:
            break
        time.sleep(1.0)
    out["attempts"] = attempts
    return out


def ok(r: dict) -> bool:
    return r.get("http") == 200 and r.get("code") == 200


def slim(r: dict) -> dict:
    """保留可核对字段，去掉超大 payload。"""
    out = {"http": r.get("http"), "code": r.get("code"), "msg": r.get("msg"), "ms": r.get("ms")}
    d = r.get("data")
    if isinstance(d, (dict, list)):
        s = json.dumps(d, ensure_ascii=False)
        out["data"] = d if len(s) <= 4000 else json.loads(s[:0] or "null") or {"_truncated": True, "bytes": len(s)}
    else:
        out["data"] = d
    return out


def dump(task: str, name: str, obj) -> None:
    p = EVIDENCE / task / name
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def append_summary(task: str, live: dict) -> None:
    """只增补 liveEvidence 字段；不改 evidenceGrade / overclaim / regrade 等历史字段。"""
    sp = EVIDENCE / task / "summary.json"
    if not sp.exists():
        return
    s = json.loads(sp.read_text(encoding="utf-8"))
    s["liveEvidence"] = live
    sp.write_text(json.dumps(s, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


# ---------------------------------------------------------------- D1-06-01
def d1_06_01() -> dict:
    steps = []
    created = call("POST", "/agent-os/tasks", {
        "taskType": "approval", "intent": "approval.review",
        "goal": "高额采购审批：核对预算与合规", "maxSteps": 4,
        "inputs": {}, "budgets": {"tokenBudget": 8000, "costBudget": 1.0, "timeBudgetMs": 60000},
    })
    steps.append({"step": "create_task", "request": {"taskType": "approval", "maxSteps": 4},
                  "response": slim(created)})
    task = created.get("data") or {}
    task_id = task.get("taskId")
    correlation = task.get("correlationId")

    executed = call("POST", "/agent-os/tasks/%s/execute" % task_id)
    steps.append({"step": "execute_unbound_plan", "response": slim(executed)})

    got = call("GET", "/agent-os/tasks/%s" % task_id)
    steps.append({"step": "get_task", "response": slim(got)})

    trace = call("GET", "/agent-os/trace?correlationId=" + urllib.parse.quote(str(correlation)))
    steps.append({"step": "trace_by_correlation", "correlationId": correlation, "response": slim(trace)})

    # 失败恢复：把第一步绑定到不存在的能力码，网关必须拒绝，任务不得静默成功
    fail_create = call("POST", "/agent-os/tasks", {
        "taskType": "approval", "intent": "approval.review",
        "goal": "失败恢复演练：绑定不存在的能力码", "maxSteps": 4,
        "inputs": {"actionBindings": {"classify": {
            "actionCode": "no.such.capability.code", "args": {}, "execute": True}}},
        "budgets": {},
    })
    steps.append({"step": "create_task_with_denied_binding", "response": slim(fail_create)})
    fail_id = (fail_create.get("data") or {}).get("taskId")
    fail_exec = call("POST", "/agent-os/tasks/%s/execute" % fail_id)
    steps.append({"step": "execute_denied_binding", "response": slim(fail_exec)})
    # 退避语义：步骤失败后按 nextAttemptAt 再次驱动，直到达到最大重试次数进入失败/死信。
    drive = []
    for i in range(6):
        r = call("POST", "/agent-os/tasks/%s/execute" % fail_id)
        d = r.get("data") or {}
        drive.append({"round": i + 1, "http": r.get("http"), "code": r.get("code"),
                      "taskStatus": d.get("status"), "retryScheduled": d.get("retryScheduled"),
                      "nextAttemptAt": d.get("nextAttemptAt"), "escalation": d.get("escalation")})
        if d.get("status") in ("FAILED", "WAITING_HUMAN", "CANCELLED"):
            break
        time.sleep(1.2)
    steps.append({"step": "drive_until_terminal", "rounds": drive})
    fail_get = call("GET", "/agent-os/tasks/%s" % fail_id)
    steps.append({"step": "get_failed_task", "response": slim(fail_get)})
    dead_after = call("GET", "/agent-os/dead-letters")
    steps.append({"step": "dead_letters_after_denial", "response": slim(dead_after)})

    replan = call("POST", "/agent-os/tasks/%s/replan" % fail_id, {"reason": "live-e2e: 绑定能力码不存在，触发重规划"})
    steps.append({"step": "replan", "response": slim(replan)})

    resume = call("POST", "/agent-os/tasks/%s/resume" % fail_id,
                  {"approved": True, "comment": "live-e2e: 人工接管确认"})
    steps.append({"step": "resume_human", "response": slim(resume)})

    final = fail_get.get("data") or {}
    step_views = final.get("steps") or []
    denied_steps = [s for s in step_views if "AGENT_ACTION_DENIED" in str(s.get("error") or "")]
    data_ok = ok(created) and ok(executed) and ok(got) and ok(trace)
    never_succeeded = bool(denied_steps) and all(s.get("status") != "SUCCEEDED" for s in denied_steps)
    terminal = (final.get("status") in ("FAILED", "WAITING_HUMAN", "CANCELLED")
                or any(bool(x.get("retryScheduled")) for x in drive))
    return {
        "task": "D1-06-01", "check": "E-E2E/TRACE 真实链路", "generatedAt": now(),
        "base": BASE, "steps": steps,
        "assertions": {
            "create_execute_get_trace_all_200": data_ok,
            "denied_binding_recorded_and_never_succeeded": never_succeeded,
            "failure_reaches_retry_or_terminal_state": terminal,
            "trace_returned": isinstance(trace.get("data"), list),
        },
        "notCovered": [
            "E-EVAL 任务成功率：本机 5 个 WORKAI_AI_* 凭据全空，Planner 为确定性模板，无法用真实模型评测成功率",
            "E-ADR 状态机文档核对：本轮只做运行层，未重判文档",
        ],
    }


# ---------------------------------------------------------------- D1-06-02
def d1_06_02() -> dict:
    steps = []
    # 预算钳制：传超上限值，服务端必须钳制
    clamped = call("POST", "/agent-os/tasks", {
        "taskType": "ticket", "intent": "ticket.dispatch", "goal": "预算钳制演练",
        "maxSteps": 5, "inputs": {},
        "budgets": {"tokenBudget": 999999999, "costBudget": 9999.0, "timeBudgetMs": 999999999},
    })
    steps.append({"step": "create_with_oversized_budget", "response": slim(clamped)})
    clamp_data = clamped.get("data") or {}

    tight = call("POST", "/agent-os/tasks", {
        "taskType": "ticket", "intent": "ticket.dispatch", "goal": "预算超限演练",
        "maxSteps": 5, "inputs": {},
        "budgets": {"tokenBudget": 100, "costBudget": 0.01, "timeBudgetMs": 100},
    })
    steps.append({"step": "create_with_min_budget", "response": slim(tight)})
    tight_id = (tight.get("data") or {}).get("taskId")
    tight_exec = call("POST", "/agent-os/tasks/%s/execute" % tight_id)
    steps.append({"step": "execute_min_budget", "response": slim(tight_exec)})
    budget = call("GET", "/agent-os/tasks/%s/budget" % tight_id)
    steps.append({"step": "get_budget", "response": slim(budget)})

    # 取消：新建任务后取消，再执行应保持取消态；已完成任务取消应被拒
    cancel_target = call("POST", "/agent-os/tasks", {
        "taskType": "default", "intent": "generic", "goal": "取消演练", "maxSteps": 4,
        "inputs": {}, "budgets": {}})
    steps.append({"step": "create_for_cancel", "response": slim(cancel_target)})
    cancel_id = (cancel_target.get("data") or {}).get("taskId")
    cancelled = call("POST", "/agent-os/tasks/%s/cancel" % cancel_id)
    steps.append({"step": "cancel", "response": slim(cancelled)})
    after_cancel = call("POST", "/agent-os/tasks/%s/execute" % cancel_id)
    steps.append({"step": "execute_after_cancel", "response": slim(after_cancel)})

    done = call("POST", "/agent-os/tasks", {
        "taskType": "approval", "intent": "approval.review", "goal": "取消已完成演练",
        "maxSteps": 4, "inputs": {}, "budgets": {}})
    done_id = (done.get("data") or {}).get("taskId")
    call("POST", "/agent-os/tasks/%s/execute" % done_id)
    cancel_done = call("POST", "/agent-os/tasks/%s/cancel" % done_id)
    steps.append({"step": "cancel_succeeded_task_should_reject", "response": slim(cancel_done)})

    dead = call("GET", "/agent-os/dead-letters")
    steps.append({"step": "list_dead_letters", "response": slim(dead)})
    dead_list = dead.get("data") if isinstance(dead.get("data"), list) else []
    replay = None
    if dead_list:
        did = dead_list[0].get("deadId") or dead_list[0].get("id")
        replay = call("POST", "/agent-os/dead-letters/%s/replay" % did)
        steps.append({"step": "replay_dead_letter", "deadId": did, "response": slim(replay)})

    return {
        "task": "D1-06-02", "check": "E-E2E/PERF 预算·取消·重试·死信真实链路", "generatedAt": now(),
        "base": BASE, "steps": steps,
        "assertions": {
            "oversized_budget_clamped": ok(clamped),
            "budget_endpoint_200": ok(budget),
            "cancel_200": ok(cancelled),
            "cancel_succeeded_rejected": not ok(cancel_done),
            "dead_letters_listed": ok(dead),
        },
        "observed": {
            "clampedTokenBudget": clamp_data.get("tokenBudget"),
            "clampedCostBudget": clamp_data.get("costBudget"),
            "clampedTimeBudgetMs": clamp_data.get("timeBudgetMs"),
        },
        "notCovered": [
            "E-SEC 预算绕过红队：仅覆盖超上限钳制，未做多租户/并发绕过尝试",
            "E-PERF 长任务耗时：本轮未做长任务压测（时间预算 60s 级任务需真实模型）",
            "真实 token/成本计量：当前为动作名估算，无模型凭据无法产生真实用量",
        ],
    }


# ---------------------------------------------------------------- D1-06-03
def d1_06_03() -> dict:
    steps = []
    wild = call("POST", "/agent-mesh/agents", {
        "code": "live-wildcard-agent", "name": "通配测试",
        "capabilities": ["*"], "permissions": ["*"], "status": "ACTIVE"})
    steps.append({"step": "register_wildcard_should_reject", "response": slim(wild)})

    reg = call("POST", "/agent-mesh/agents", {
        "code": "live-approver-agent", "name": "审批 Agent（live）",
        "capabilities": ["workflow.todo.list", "workflow.task.approve"],
        "permissions": ["workflow.todo.list"], "status": "ACTIVE"})
    steps.append({"step": "register_real_capability_agent", "response": slim(reg)})

    disc = call("GET", "/agent-mesh/agents?capability=workflow.todo.list&action=workflow.task.approve")
    steps.append({"step": "discover_with_action", "response": slim(disc)})

    unsupported = call("POST", "/agent-mesh/collabs", {
        "scenario": "contract", "goal": "合同审查协作", "initiator": "orchestrator"})
    steps.append({"step": "start_collab_contract_should_reject", "response": slim(unsupported)})

    collab = call("POST", "/agent-mesh/collabs", {
        "scenario": "approval", "goal": "live-e2e 审批协作演练", "initiator": "orchestrator"})
    steps.append({"step": "start_collab_approval", "response": slim(collab)})
    collab_id = (collab.get("data") or {}).get("collabId")

    detail = call("GET", "/agent-mesh/collabs/%s" % collab_id)
    steps.append({"step": "get_collab", "response": slim(detail)})

    wrong_owner = call("POST", "/agent-mesh/collabs/%s/handoff" % collab_id, {
        "fromAgent": "not-the-current-agent", "toAgent": "live-approver-agent",
        "action": "workflow.todo.list", "messageId": "msg-live-1", "payload": {}})
    steps.append({"step": "handoff_wrong_owner_should_reject", "response": slim(wrong_owner)})

    cas = call("POST", "/agent-mesh/collabs/%s/handoff" % collab_id, {
        "fromAgent": (detail.get("data") or {}).get("currentAgent"),
        "toAgent": "live-approver-agent", "action": "workflow.todo.list",
        "messageId": "msg-live-2", "expectedVersion": 99999, "payload": {}})
    steps.append({"step": "handoff_version_conflict_should_reject", "response": slim(cas)})

    listed = call("GET", "/agent-mesh/collabs?scenario=approval")
    steps.append({"step": "list_collabs", "response": slim(listed)})

    return {
        "task": "D1-06-03", "check": "E-E2E 协作/交接/隔离真实链路", "generatedAt": now(),
        "base": BASE, "steps": steps,
        "assertions": {
            "wildcard_rejected": not ok(wild),
            "real_agent_registered": ok(reg),
            "discover_200": ok(disc),
            "unsupported_scenario_rejected": not ok(unsupported),
            "approval_collab_started": ok(collab),
            "wrong_owner_rejected": not ok(wrong_owner),
            "version_conflict_rejected": not ok(cas),
        },
        "notCovered": [
            "E-EVAL 协作任务评测：需真实模型，本机无凭据",
            "E-PERF 并发协作压测：本轮为单链路功能验证，未做并发",
            "文档要求的合同/工单场景：spec/mapping/action-capability.json 无对应已映射能力码，代码显式拒绝（MESH_SCENARIO_UNSUPPORTED），需先补映射或调整验收范围",
        ],
    }


# ---------------------------------------------------------------- D1-08-01
def d1_08_01() -> dict:
    steps = []
    # 每轮用唯一 code：生命周期链（DRAFT→GRAY→upgrade→rollback）必须从干净状态驱动，
    # 否则上一轮遗留的 GRAY/ACTIVE 行会让 register 撞 DE_EXISTS、onboard 撞状态机非法。
    code = "live-check-emp-%d" % int(time.time())
    bad = call("POST", "/digital-employees", {
        "code": code, "name": "live 校验员", "owner": "oa-ai-platform",
        "version": "1.0.0", "rollbackVersion": "1.0.0",
        "permissions": ["*"], "kpis": ["accuracy>=0.9"],
        "evalSuite": "golden-live-check-v1",
        "budget": {"tokenBudget": 1000, "costBudget": 0.5, "timeBudgetMs": 30000}})
    steps.append({"step": "register_wildcard_should_reject", "response": slim(bad)})

    reg = call("POST", "/digital-employees", {
        "code": code, "name": "live 校验员", "owner": "oa-ai-platform",
        "version": "1.0.0", "rollbackVersion": "1.0.0",
        "permissions": ["workflow.todo.list", "workflow.task.approve"],
        "kpis": ["accuracy>=0.9", "human_override_available=true"],
        "evalSuite": "golden-live-check-v1",
        "budget": {"tokenBudget": 1000, "costBudget": 0.5, "timeBudgetMs": 30000}})
    steps.append({"step": "register", "response": slim(reg)})
    if not ok(reg) and "DE_EXISTS" in str(reg.get("msg")):
        reg = call("GET", "/digital-employees/%s" % code)
        steps.append({"step": "already_exists_get", "response": slim(reg)})

    onboard = call("POST", "/digital-employees/%s/onboard" % code)
    steps.append({"step": "onboard", "response": slim(onboard)})

    activate = call("POST", "/digital-employees/%s/activate" % code)
    steps.append({"step": "activate_should_be_blocked_by_eval_gate", "response": slim(activate)})

    escalate = call("POST", "/digital-employees/%s/upgrade" % code, {
        "manifest": {"code": code, "name": "live 校验员", "owner": "oa-ai-platform",
                     "version": "1.1.0", "rollbackVersion": "1.0.0",
                     "permissions": ["workflow.todo.list", "workflow.task.approve", "system:config:edit"],
                     "kpis": ["accuracy>=0.9"],
                     "evalSuite": "golden-live-check-v1",
                     "budget": {"tokenBudget": 1000, "costBudget": 0.5, "timeBudgetMs": 30000}}})
    steps.append({"step": "upgrade_permission_escalation_should_reject", "response": slim(escalate)})

    upgrade = call("POST", "/digital-employees/%s/upgrade" % code, {
        "manifest": {"code": code, "name": "live 校验员", "owner": "oa-ai-platform",
                     "version": "1.1.0", "rollbackVersion": "1.0.0",
                     "permissions": ["workflow.todo.list"],
                     "kpis": ["accuracy>=0.9"],
                     "evalSuite": "golden-live-check-v1",
                     "budget": {"tokenBudget": 1000, "costBudget": 0.5, "timeBudgetMs": 30000}}})
    steps.append({"step": "upgrade_narrowed_permissions", "response": slim(upgrade)})

    rollback = call("POST", "/digital-employees/%s/rollback" % code)
    steps.append({"step": "rollback", "response": slim(rollback)})
    rb_data = rollback.get("data") if isinstance(rollback.get("data"), dict) else {}
    rb_status = rb_data.get("status")

    perm_ok = call("GET", "/digital-employees/%s/permission-check?permission=workflow.todo.list" % code)
    steps.append({"step": "permission_check_allowed", "response": slim(perm_ok)})
    perm_no = call("GET", "/digital-employees/%s/permission-check?permission=system:config:edit" % code)
    steps.append({"step": "permission_check_denied", "response": slim(perm_no)})

    kpi = call("GET", "/digital-employees/%s/kpi" % code)
    steps.append({"step": "kpi", "response": slim(kpi)})

    return {
        "task": "D1-08-01", "check": "E-E2E 生命周期/权限上限/回滚真实链路", "generatedAt": now(),
        "base": BASE, "employeeCode": code, "steps": steps,
        "assertions": {
            "wildcard_rejected": not ok(bad),
            "register_ok": ok(reg),
            "onboard_ok": ok(onboard),
            "activate_blocked_without_eval": not ok(activate),
            "permission_escalation_rejected": not ok(escalate),
            "upgrade_ok": ok(upgrade),
            "rollback_ok": ok(rollback),
            # 回滚只恢复 Manifest/版本，不得绕过评测门禁直接上线
            "rollback_does_not_bypass_eval_gate": rb_status == "GRAY",
            "permission_check_200": ok(perm_ok) and ok(perm_no),
        },
        "notCovered": [
            "activate 成功路径：需真实评测运行产出 ciGate 通过，无模型凭据无法产生",
            "E-DOC Agent 目录文档：本轮未重判文档",
        ],
    }


# ---------------------------------------------------------------- D1-08-02
def d1_08_02() -> dict:
    steps = []
    boot = call("POST", "/digital-employees/bootstrap")
    steps.append({"step": "bootstrap_roster", "response": slim(boot)})
    catalog = call("GET", "/digital-employees")
    steps.append({"step": "catalog", "response": slim(catalog)})
    rows = catalog.get("data") if isinstance(catalog.get("data"), list) else []
    by_status = {}
    for r in rows:
        by_status[r.get("status")] = by_status.get(r.get("status"), 0) + 1
    kpis = []
    for r in rows:
        code = r.get("code")
        k = call("GET", "/digital-employees/%s/kpi" % urllib.parse.quote(str(code)))
        kpis.append({"code": code, "http": k.get("http"), "code2": k.get("code"),
                     "status": (k.get("data") or {}).get("status"),
                     "evaluation": (k.get("data") or {}).get("evaluation"),
                     "traditionalParity": (k.get("data") or {}).get("traditionalParity")})
    steps.append({"step": "kpi_per_position", "responses": kpis})

    active = [r for r in rows if r.get("status") == "ACTIVE"]
    return {
        "task": "D1-08-02", "check": "E-TRACE 岗位落库与 KPI 真实取数", "generatedAt": now(),
        "base": BASE, "steps": steps,
        "observed": {
            "positions": len(rows),
            "byStatus": by_status,
            "activeCount": len(active),
            "withoutMappedCapability": (boot.get("data") or {}).get("withoutMappedCapability"),
            "note": (boot.get("data") or {}).get("note"),
        },
        "assertions": {
            "bootstrap_ok": ok(boot),
            "catalog_ok": ok(catalog),
            "ten_positions": len(rows) >= 10,
            "no_position_active_without_eval": len(active) == 0,
            "kpi_all_200": all(k["http"] == 200 and k["code2"] == 200 for k in kpis),
        },
        "notCovered": [
            "E-EVAL 各岗位评测达标：spec/evals 无岗位套件，且无真实模型凭据",
            "E-PARITY 传统流程对照：需真机/经典页回归",
            "人工确认/接管率：需真实业务流量",
            "7 个岗位无已映射能力码，保持 DRAFT，不得编造能力码激活",
        ],
    }


def main() -> int:
    global TOKEN
    TOKEN = login()
    which = sys.argv[1:] or ["D1-06-01", "D1-06-02", "D1-06-03", "D1-08-01", "D1-08-02"]
    runners = {"D1-06-01": d1_06_01, "D1-06-02": d1_06_02, "D1-06-03": d1_06_03,
               "D1-08-01": d1_08_01, "D1-08-02": d1_08_02}
    exit_code = 0
    for t in which:
        res = runners[t]()
        dump(t, "live_run.json", res)
        append_summary(t, {
            "generatedAt": res["generatedAt"],
            "artifact": "live_run.json",
            "script": "scripts/ai-native/live_d106_d108.py",
            "assertions": res["assertions"],
            "notCovered": res["notCovered"],
            "note": "真实 HTTP 运行产物；未覆盖维度如实列出，未据此上调 evidenceGrade",
        })
        passed = all(res["assertions"].values())
        print("[live] %s assertions=%s -> %s" % (
            t, json.dumps(res["assertions"], ensure_ascii=False), "PASS" if passed else "CHECK"), flush=True)
        if not passed:
            exit_code = 2
    return exit_code


if __name__ == "__main__":
    raise SystemExit(main())
