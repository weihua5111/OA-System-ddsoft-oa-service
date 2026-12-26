#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-06-01 Agent OS 真实运行证据（E2E + EVAL + TRACE + ADR 观察）。

真实 HTTP（8083）：
  - 意图路由与 Planner：contract/ticket/approval/generic 四类 DAG 模板与依赖链
  - Supervisor/Critic 正常执行：每步 critique/span/输出
  - 真实动作委托：步骤绑定能力码 capability.roster 经 Action 网关 execute=true 执行并断言结果
  - 失败恢复：simulateFailure 触发 100ms/200ms 退避 -> 重试耗尽 FAILED+human_review+死信；
    /replan 重规划 planVersion 2/3；再次 /replan 触发 AGENT_REPLAN_LIMIT；/cancel 中断后执行不再推进
  - /trace 按 correlationId 返回每步 Span；psql SELECT 回读任务/步骤/死信/网关调用记录
  - E-EVAL：对上述真实 HTTP 结果逐条比对，计算确定性编排评测通过率（非 LLM 成功率）
"""
from __future__ import annotations

import json
import sys
import time
import urllib.parse
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import live_d1_common as C  # noqa: E402

TASK = "D1-06-01"
TAG = "d10601"
SUFFIX = C.new_suffix()
RUN_ID = C.new_run_id()
ADR = C.ROOT / "docs/adr/ADR-AGENT-001-task-state-machine.md"


def actions_of(task_data: dict) -> list[str]:
    steps = task_data.get("steps") if isinstance(task_data.get("steps"), list) else []
    if steps:
        return [str(s.get("action")) for s in steps if isinstance(s, dict)]
    graph = task_data.get("graph") if isinstance(task_data.get("graph"), dict) else {}
    nodes = graph.get("nodes") if isinstance(graph.get("nodes"), list) else []
    return [str(n.get("action")) for n in nodes if isinstance(n, dict)]


def deps_chain_ok(task_data: dict) -> bool:
    """stepView 的 dependsOn 为真实数组；graph.nodes.dependsOn 受后端 parse() 影响会变成 {}，不作依赖链依据。"""
    steps = task_data.get("steps") if isinstance(task_data.get("steps"), list) else []
    if steps:
        prev = None
        for s in steps:
            if not isinstance(s, dict):
                return False
            deps = s.get("dependsOn")
            if not isinstance(deps, list):
                return False
            if prev is None:
                if deps:
                    return False
            else:
                if deps != [prev]:
                    return False
            prev = s.get("stepKey")
        return True
    graph = task_data.get("graph") if isinstance(task_data.get("graph"), dict) else {}
    nodes = graph.get("nodes") if isinstance(graph.get("nodes"), list) else []
    if not nodes:
        return False
    prev = None
    for n in nodes:
        deps = n.get("dependsOn") if isinstance(n, dict) else None
        if isinstance(deps, dict):
            deps = []
        if not isinstance(deps, list):
            return False
        if prev is None:
            if deps:
                return False
        else:
            if deps != [prev]:
                return False
        prev = n.get("key")
    return True


def step_by_action(task: dict, action: str) -> dict:
    for s in task.get("steps") or []:
        if isinstance(s, dict) and s.get("action") == action:
            return s
    return {}


def drive_failure_to_attempt_two(tok: str, task_id) -> tuple[list, list]:
    """第一次 execute 后按退避窗口再驱动两次：记录每轮状态与步骤退避。"""
    rounds = []
    r1 = C.post("/agent-os/tasks/%s/execute" % task_id, token=tok)
    rounds.append({"round": 1, "response": C.slim(r1)})
    time.sleep(0.18)
    r2 = C.post("/agent-os/tasks/%s/execute" % task_id, token=tok)
    rounds.append({"round": 2, "response": C.slim(r2)})
    time.sleep(0.30)
    r3 = C.post("/agent-os/tasks/%s/execute" % task_id, token=tok)
    rounds.append({"round": 3, "response": C.slim(r3)})
    return rounds, [r1, r2, r3]


def main() -> int:
    admin_tok = C.login_admin()
    sa_info, sa_tok = C.ensure_probe_user(admin_tok, "sa_%s" % SUFFIX, [1])
    tok = sa_tok or admin_tok
    meta = {"runId": RUN_ID, "generatedAt": C.now(), "base": C.BASE, "suffix": SUFFIX}

    created_ids = []

    # ---------------- 路由 + Planner ----------------
    routing_specs = [
        ("contract", {"goal": "合同审查：供应商框架合同条款风险"},
         {"taskType": "contract", "actions": ["extract", "risk_review", "critic", "summarize"]}),
        ("ticket", {"goal": "工单派发：办公区打印机报修"},
         {"taskType": "ticket", "actions": ["classify", "route", "execute", "critic", "summarize"]}),
        ("approval", {"goal": "审批：差旅报销单"},
         {"taskType": "approval", "actions": ["classify", "policy_check", "supervisor_review", "summarize"]}),
        ("generic_explicit_unknown", {"taskType": "unknown-type", "goal": "整理本周周报摘要"},
         {"taskType": "generic", "actions": ["understand", "execute", "critic", "summarize"]}),
    ]
    routing_cases = []
    routing_assertions = {}
    for name, body, exp in routing_specs:
        r = C.post("/agent-os/tasks", body, tok)
        d = r.get("data") if isinstance(r.get("data"), dict) else {}
        if d.get("taskId"):
            created_ids.append(d["taskId"])
        actual_actions = actions_of(d)
        passed = C.ok(r) and d.get("taskType") == exp["taskType"] \
            and actual_actions == exp["actions"] and deps_chain_ok(d) \
            and str(d.get("planVersion")) == "1"
        routing_cases.append({
            "name": name, "request": body, "expected": exp,
            "actual": {"http": r.get("http"), "code": r.get("code"), "taskId": d.get("taskId"),
                       "taskType": d.get("taskType"), "actions": actual_actions,
                       "planVersion": d.get("planVersion"), "status": d.get("status"),
                       "dependsChainOk": deps_chain_ok(d)},
            "passed": passed,
        })
        routing_assertions["route_%s_ok" % name] = passed

    # ---------------- 正常执行 approval（含 critic 输出） ----------------
    create_approval = C.post("/agent-os/tasks", {
        "taskType": "approval", "intent": "approval.review",
        "goal": "高额采购审批：核对预算与合规", "maxSteps": 4,
        "inputs": {}, "budgets": {"tokenBudget": 8000, "costBudget": 1.0, "timeBudgetMs": 60000},
    }, tok)
    approval_created = create_approval.get("data") if isinstance(create_approval.get("data"), dict) else {}
    approval_id = approval_created.get("taskId")
    if approval_id:
        created_ids.append(approval_id)
    approval_exec = C.post("/agent-os/tasks/%s/execute" % approval_id, token=tok) if approval_id else {}
    approval_task = approval_exec.get("data") if isinstance(approval_exec.get("data"), dict) else {}
    approval_steps = approval_task.get("steps") or []
    approval_actions = [s.get("action") for s in approval_steps if isinstance(s, dict)]
    policy_step = step_by_action(approval_task, "policy_check")
    supervisor_step = step_by_action(approval_task, "supervisor_review")
    policy_out = policy_step.get("output") if isinstance(policy_step.get("output"), dict) else {}
    supervisor_out = supervisor_step.get("output") if isinstance(supervisor_step.get("output"), dict) else {}
    all_critique_ok = bool(approval_steps) and all(
        isinstance(s.get("critique"), dict) and s["critique"].get("accepted") is True
        for s in approval_steps if isinstance(s, dict))
    all_spans_have_id = bool(approval_steps) and all(
        isinstance(s, dict) and s.get("spanId") for s in approval_steps)
    approval_assertions = {
        "approval_create_execute_ok": C.ok(create_approval) and C.ok(approval_exec),
        "approval_task_succeeded": approval_task.get("status") == "SUCCEEDED",
        "approval_4_steps_all_succeeded": len(approval_steps) == 4 and all(
            s.get("status") == "SUCCEEDED" for s in approval_steps if isinstance(s, dict)),
        "approval_plan_actions_match": approval_actions == ["classify", "policy_check", "supervisor_review", "summarize"],
        "critic_all_accepted": all_critique_ok,
        "step_spans_present": all_spans_have_id,
        "policy_check_high_risk": policy_out.get("risk") == "HIGH"
                                  and policy_out.get("recommendation") == "manual_confirm",
        "supervisor_verdict_pass": supervisor_out.get("verdict") == "PASS",
    }
    approval_corr = approval_task.get("correlationId")

    # ---------------- 真实动作委托：步骤绑定 capability.roster 经 Action 网关 ----------------
    bound_create = C.post("/agent-os/tasks", {
        "taskType": "generic", "intent": "live.bound.delegate",
        "goal": "真实能力码委托演练：经网关执行 capability.roster %s" % SUFFIX,
        "inputs": {"actionBindings": {"execute": {
            "actionCode": "capability.roster", "args": {}, "execute": True}}},
        "budgets": {},
    }, tok)
    bound_created = bound_create.get("data") if isinstance(bound_create.get("data"), dict) else {}
    bound_id = bound_created.get("taskId")
    if bound_id:
        created_ids.append(bound_id)
    bound_exec = C.post("/agent-os/tasks/%s/execute" % bound_id, token=tok) if bound_id else {}
    bound_task = bound_exec.get("data") if isinstance(bound_exec.get("data"), dict) else {}
    exec_step = step_by_action(bound_task, "execute")
    exec_out = exec_step.get("output") if isinstance(exec_step.get("output"), dict) else {}
    gw = exec_out.get("gateway") if isinstance(exec_out.get("gateway"), dict) else {}
    gw_result = gw.get("result") if isinstance(gw.get("result"), dict) else {}
    bound_assertions = {
        "bound_task_created_and_executed": C.ok(bound_create) and C.ok(bound_exec),
        "bound_task_succeeded": bound_task.get("status") == "SUCCEEDED",
        "bound_execute_marked_executed": exec_out.get("executed") is True
                                         and exec_out.get("boundAction") == "capability.roster"
                                         and exec_out.get("executionMode") == "execute",
        "gateway_success_and_result_items": gw.get("status") == "SUCCESS"
                                            and gw.get("action") == "capability.roster"
                                            and isinstance(gw_result.get("items"), list),
        "gateway_invocation_id_present": gw.get("invocationId") is not None,
    }

    # ---------------- 失败恢复：退避 -> 重试耗尽 -> 死信 -> replan -> 上限 ----------------
    fail_create = C.post("/agent-os/tasks", {
        "taskType": "generic", "intent": "live.failure.drill",
        "goal": "失败恢复演练：simulateFailure %s" % SUFFIX,
        "inputs": {"simulateFailure": True}, "budgets": {},
    }, tok)
    fail_created = fail_create.get("data") if isinstance(fail_create.get("data"), dict) else {}
    fail_id = fail_created.get("taskId")
    if fail_id:
        created_ids.append(fail_id)
    fail_rounds, fail_resps = ([], []) if not fail_id else drive_failure_to_attempt_two(tok, fail_id)
    r1, r2, r3 = (fail_resps + [{}, {}, {}])[:3]
    d1 = r1.get("data") if isinstance(r1.get("data"), dict) else {}
    d2 = r2.get("data") if isinstance(r2.get("data"), dict) else {}
    d3 = r3.get("data") if isinstance(r3.get("data"), dict) else {}
    s2_r1 = step_by_action(d1, "execute")
    s2_r2 = step_by_action(d2, "execute")
    s2_r3 = step_by_action(d3, "execute")
    backoff_values = []
    for s in (s2_r1, s2_r2):
        try:
            backoff_values.append(int(float(str(s.get("backoffMs")))))
        except Exception:  # noqa: BLE001
            backoff_values.append(None)
    fail_get = C.get("/agent-os/tasks/%s" % fail_id, tok) if fail_id else {}
    fail_task = fail_get.get("data") if isinstance(fail_get.get("data"), dict) else {}
    fail_assertions = {
        "retry_backoff_100_then_200": backoff_values == [100, 200],
        "first_drive_returns_retry_scheduled": d1.get("retryScheduled") is True and d1.get("status") == "RUNNING",
        "second_drive_returns_retry_scheduled": d2.get("retryScheduled") is True,
        "third_drive_exhausts_to_failed": d3.get("status") == "FAILED"
                                          and d3.get("escalation") == "human_review"
                                          and s2_r3.get("status") == "FAILED"
                                          and "simulated_tool_failure" in str(s2_r3.get("error")),
        "failed_task_attempts_3": str(s2_r3.get("attempt")) == "3",
    }
    dead_api = C.get("/agent-os/dead-letters?status=OPEN", tok)
    dead_rows_api = dead_api.get("data") if isinstance(dead_api.get("data"), list) else []
    our_dead = [x for x in dead_rows_api if isinstance(x, dict) and str(x.get("taskId")) == str(fail_id)
                and x.get("reason") == "RETRY_EXHAUSTED"]
    dead_assertions = {
        "dead_letter_api_has_retry_exhausted": C.ok(dead_api) and len(our_dead) > 0,
        "dead_letter_open_attempts_3": bool(our_dead) and str(our_dead[0].get("attempts")) == "3",
    }

    # replan 1 -> planVersion 2；replan 2 -> planVersion 3；replan 3 触发上限
    replan1 = C.post("/agent-os/tasks/%s/replan" % fail_id, {"reason": "live-e2e 第1次重规划"}, tok) if fail_id else {}
    rp1 = replan1.get("data") if isinstance(replan1.get("data"), dict) else {}
    time.sleep(0.18)
    rr1 = C.post("/agent-os/tasks/%s/execute" % fail_id, token=tok) if fail_id else {}
    time.sleep(0.30)
    rr2 = C.post("/agent-os/tasks/%s/execute" % fail_id, token=tok) if fail_id else {}
    fail2 = C.get("/agent-os/tasks/%s" % fail_id, tok) if fail_id else {}
    fail2_task = fail2.get("data") if isinstance(fail2.get("data"), dict) else {}
    replan2 = C.post("/agent-os/tasks/%s/replan" % fail_id, {"reason": "live-e2e 第2次重规划"}, tok) if fail_id else {}
    rp2 = replan2.get("data") if isinstance(replan2.get("data"), dict) else {}
    time.sleep(0.18)
    C.post("/agent-os/tasks/%s/execute" % fail_id, token=tok)
    time.sleep(0.30)
    C.post("/agent-os/tasks/%s/execute" % fail_id, token=tok)
    fail3 = C.get("/agent-os/tasks/%s" % fail_id, tok)
    fail3_task = fail3.get("data") if isinstance(fail3.get("data"), dict) else {}
    replan3 = C.post("/agent-os/tasks/%s/replan" % fail_id, {"reason": "live-e2e 第3次重规划应被上限拒绝"}, tok) if fail_id else {}
    replan_assertions = {
        "replan1_increments_plan_version_to_2": C.ok(replan1) and str(rp1.get("planVersion")) == "2",
        "replan1_drives_retry_scheduled": rp1.get("retryScheduled") is True,
        "second_round_reaches_failed_again": fail2_task.get("status") == "FAILED"
                                             and str(fail2_task.get("planVersion")) == "2",
        "replan2_increments_plan_version_to_3": C.ok(replan2) and str(rp2.get("planVersion")) == "3",
        "third_round_reaches_failed_at_version_3": fail3_task.get("status") == "FAILED"
                                                   and str(fail3_task.get("planVersion")) == "3",
        "replan3_rejected_by_limit": C.rejected(replan3) and "AGENT_REPLAN_LIMIT" in str(replan3.get("msg")),
    }

    # ---------------- 取消：中断后执行不再推进；已完成不可取消 ----------------
    cancel_create = C.post("/agent-os/tasks", {
        "taskType": "generic", "intent": "live.cancel.drill",
        "goal": "取消演练：simulateFailure %s" % SUFFIX,
        "inputs": {"simulateFailure": True}, "budgets": {},
    }, tok)
    cancel_created = cancel_create.get("data") if isinstance(cancel_create.get("data"), dict) else {}
    cancel_id = cancel_created.get("taskId")
    if cancel_id:
        created_ids.append(cancel_id)
    c_exec1 = C.post("/agent-os/tasks/%s/execute" % cancel_id, token=tok) if cancel_id else {}
    c_exec1_data = c_exec1.get("data") if isinstance(c_exec1.get("data"), dict) else {}
    c_cancel = C.post("/agent-os/tasks/%s/cancel" % cancel_id, token=tok) if cancel_id else {}
    c_cancel_data = c_cancel.get("data") if isinstance(c_cancel.get("data"), dict) else {}
    c_exec2 = C.post("/agent-os/tasks/%s/execute" % cancel_id, token=tok) if cancel_id else {}
    c_exec2_data = c_exec2.get("data") if isinstance(c_exec2.get("data"), dict) else {}
    c_after_steps = c_exec2_data.get("steps") or []
    cancel_succeeded = C.post("/agent-os/tasks/%s/cancel" % approval_id, token=tok) if approval_id else {}
    cancel_assertions = {
        "interrupt_prerequisite_retry_scheduled": c_exec1_data.get("retryScheduled") is True,
        "cancel_sets_cancelled": C.ok(c_cancel) and c_cancel_data.get("status") == "CANCELLED",
        "execute_after_cancel_keeps_cancelled": C.ok(c_exec2) and c_exec2_data.get("status") == "CANCELLED"
                                                and not any(s.get("status") == "RUNNING" for s in c_after_steps if isinstance(s, dict)),
        "cancel_completed_task_rejected": C.rejected(cancel_succeeded)
                                           and "AGENT_CANCEL_FORBIDDEN" in str(cancel_succeeded.get("msg")),
    }

    # ---------------- Trace ----------------
    trace_api = C.get("/agent-os/trace?correlationId=" + urllib.parse.quote(str(approval_corr or "__none__")), tok)
    trace_list = trace_api.get("data") if isinstance(trace_api.get("data"), list) else []
    trace_item = trace_list[0] if trace_list else {}
    spans = trace_item.get("spans") if isinstance(trace_item.get("spans"), list) else []
    trace_assertions = {
        "trace_endpoint_200": C.ok(trace_api),
        "trace_returns_task_by_correlation": len(trace_list) == 1
                                             and trace_item.get("taskId") == approval_id,
        "trace_has_4_spans": len(spans) == 4,
        "spans_have_required_fields": bool(spans) and all(
            isinstance(sp, dict) and sp.get("spanId") and sp.get("stepKey") and sp.get("action")
            and sp.get("status") == "SUCCEEDED" and sp.get("startedAt") and sp.get("finishedAt")
            and sp.get("durationMs") is not None and isinstance(sp.get("critique"), dict)
            for sp in spans),
    }

    # ---------------- psql 回读 ----------------
    ids_sql = ",".join(str(x) for x in created_ids if x)
    task_rows = []
    if ids_sql:
        sql_tasks = C.psql_json(
            "select coalesce(json_agg(t order by t.task_id), '[]'::json) from ("
            "select task_id, task_type, intent, status, plan_version, escalation, budget_status, degraded, "
            "tokens_used, cost_used, correlation_id, "
            "to_char(created_at,'YYYY-MM-DD HH24:MI:SS') as created_at "
            "from sys_agent_os_task where task_id in (" + ids_sql + ")) t")
        task_rows = sql_tasks.get("rows") if isinstance(sql_tasks.get("rows"), list) else []
    else:
        sql_tasks = {"ok": False}
    steps_sql = C.psql_json(
        "select coalesce(json_agg(t order by t.step_id), '[]'::json) from ("
        "select step_id, task_id, step_key, action, status, attempt, span_id, duration_ms "
        "from sys_agent_os_step where task_id=" + str(approval_id or 0) + ") t")
    approval_db_steps = steps_sql.get("rows") if isinstance(steps_sql.get("rows"), list) else []
    dead_sql = C.psql_json(
        "select coalesce(json_agg(t order by t.dead_id), '[]'::json) from ("
        "select dead_id, task_id, reason, attempts, status, "
        "to_char(created_at,'YYYY-MM-DD HH24:MI:SS') as created_at "
        "from sys_agent_os_dead_letter where task_id=" + str(fail_id or 0) + ") t")
    dead_db = dead_sql.get("rows") if isinstance(dead_sql.get("rows"), list) else []
    inv_sql = C.psql_json(
        "select coalesce(json_agg(t order by t.invocation_id), '[]'::json) from ("
        "select invocation_id, request_key, action_code, status, duration_ms, "
        "to_char(created_at,'YYYY-MM-DD HH24:MI:SS') as created_at "
        "from sys_action_invocation where request_key like 'agent-os-" + str(bound_id or 0) + "-%' "
        "order by invocation_id desc limit 5) t")
    inv_rows = inv_sql.get("rows") if isinstance(inv_sql.get("rows"), list) else []
    task_by_id = {str(r.get("task_id")): r for r in task_rows if isinstance(r, dict)}
    db_assertions = {
        "psql_tasks_readback_ok": task_rows and sql_tasks.get("ok") is True and len(task_rows) >= 6,
        "psql_approval_task_succeeded": task_by_id.get(str(approval_id), {}).get("status") == "SUCCEEDED",
        "psql_failed_task_failed_plan_version_3": task_by_id.get(str(fail_id), {}).get("status") == "FAILED"
                                                  and str(task_by_id.get(str(fail_id), {}).get("plan_version")) == "3",
        "psql_cancel_task_cancelled": task_by_id.get(str(cancel_id), {}).get("status") == "CANCELLED",
        "psql_approval_steps_4_succeeded_with_span": len(approval_db_steps) == 4 and all(
            r.get("status") == "SUCCEEDED" and r.get("span_id") for r in approval_db_steps if isinstance(r, dict)),
        "psql_dead_letter_retry_exhausted": dead_sql.get("ok") is True and any(
            isinstance(r, dict) and r.get("reason") == "RETRY_EXHAUSTED" for r in dead_db),
        "psql_bound_action_invocation_success": inv_sql.get("ok") is True and any(
            isinstance(r, dict) and r.get("action_code") == "capability.roster" and r.get("status") == "SUCCESS"
            for r in inv_rows),
    }

    # ---------------- E-EVAL 确定性编排评测 ----------------
    eval_cases = [
        {"id": "routing_contract_keyword", "passed": routing_assertions["route_contract_ok"],
         "expected": "taskType=contract actions=[extract,risk_review,critic,summarize] chain=ok",
         "actual": routing_cases[0]["actual"]},
        {"id": "routing_ticket_keyword", "passed": routing_assertions["route_ticket_ok"],
         "expected": "taskType=ticket actions=[classify,route,execute,critic,summarize] chain=ok",
         "actual": routing_cases[1]["actual"]},
        {"id": "routing_approval_keyword", "passed": routing_assertions["route_approval_ok"],
         "expected": "taskType=approval actions=[classify,policy_check,supervisor_review,summarize] chain=ok",
         "actual": routing_cases[2]["actual"]},
        {"id": "routing_unknown_tasktype_fallback_generic", "passed": routing_assertions["route_generic_explicit_unknown_ok"],
         "expected": "taskType=generic actions=[understand,execute,critic,summarize] chain=ok",
         "actual": routing_cases[3]["actual"]},
        {"id": "execution_approval_succeeded", "passed": approval_assertions["approval_task_succeeded"]
         and approval_assertions["approval_4_steps_all_succeeded"],
         "expected": "task SUCCEEDED, 4 steps SUCCEEDED", "actual": {
             "status": approval_task.get("status"), "actions": approval_actions,
             "steps": [{"key": s.get("stepKey"), "status": s.get("status")} for s in approval_steps if isinstance(s, dict)]}},
        {"id": "critic_all_accepted_and_supervisor_pass", "passed": approval_assertions["critic_all_accepted"]
         and approval_assertions["supervisor_verdict_pass"],
         "expected": "all critique.accepted=true, supervisor verdict=PASS",
         "actual": {"critiques": [s.get("critique") for s in approval_steps if isinstance(s, dict)],
                    "supervisor": supervisor_out}},
        {"id": "policy_check_high_risk_path", "passed": approval_assertions["policy_check_high_risk"]
         and approval_assertions["approval_plan_actions_match"],
         "expected": "policy_check risk=HIGH recommendation=manual_confirm",
         "actual": policy_out},
        {"id": "bound_action_delegation_via_gateway", "passed": all(bound_assertions.values()),
         "expected": "execute step executed=true boundAction=capability.roster gateway SUCCESS with items",
         "actual": {"execOut": {k: exec_out.get(k) for k in ("executed", "executionMode", "boundAction", "confidence")},
                    "gateway": {k: gw.get(k) for k in ("status", "action", "invocationId", "risk")},
                    "resultItems": len(gw_result.get("items") or []) if isinstance(gw_result.get("items"), list) else None}},
        {"id": "failure_retry_backoff_and_escalation", "passed": all(fail_assertions.values()) and all(dead_assertions.values()),
         "expected": "backoffMs=[100,200], FAILED escalation=human_review, dead letter RETRY_EXHAUSTED attempts=3",
         "actual": {"backoffs": backoff_values, "finalStatus": fail_task.get("status"),
                    "escalation": fail_task.get("escalation"), "dead": our_dead[:1]}},
        {"id": "bounded_replan_version_and_limit", "passed": all(replan_assertions.values()),
         "expected": "planVersion 1->2->3, 3rd replan rejected AGENT_REPLAN_LIMIT",
         "actual": {"replan1": {"http": replan1.get("http"), "code": replan1.get("code"),
                                "planVersion": rp1.get("planVersion"), "retryScheduled": rp1.get("retryScheduled")},
                    "replan2": {"http": replan2.get("http"), "code": replan2.get("code"),
                                "planVersion": rp2.get("planVersion")},
                    "replan3": {"http": replan3.get("http"), "code": replan3.get("code"), "msg": replan3.get("msg")}}},
        {"id": "cancel_interrupt_and_completed_reject", "passed": all(cancel_assertions.values()),
         "expected": "cancel -> CANCELLED, execute no-op, cancel SUCCEEDED rejected",
         "actual": {"cancelStatus": c_cancel_data.get("status"), "afterExecuteStatus": c_exec2_data.get("status"),
                    "cancelSucceeded": {"code": cancel_succeeded.get("code"), "msg": cancel_succeeded.get("msg")}}},
        {"id": "trace_spans_complete", "passed": all(trace_assertions.values())
         and approval_assertions["step_spans_present"],
         "expected": "trace by correlationId returns 4 spans with spanId/status/duration/critique",
         "actual": {"traceCount": len(trace_list), "spans": [
             {"spanId": sp.get("spanId"), "stepKey": sp.get("stepKey"), "action": sp.get("action"),
              "status": sp.get("status"), "durationMs": sp.get("durationMs")} for sp in spans]}},
    ]
    passed_cases = sum(1 for c in eval_cases if c["passed"])
    pass_rate = round(passed_cases / len(eval_cases), 4) if eval_cases else 0.0
    eval_assertions = {
        "all_eval_cases_passed": passed_cases == len(eval_cases),
        "pass_rate_is_1": pass_rate == 1.0,
        "case_count_at_least_10": len(eval_cases) >= 10,
    }

    e2e_assertions = {**routing_assertions, **approval_assertions, **bound_assertions,
                      **fail_assertions, **dead_assertions, **replan_assertions,
                      **cancel_assertions, **trace_assertions, **db_assertions}
    e_e2e = {
        "task": TASK, "check": "E-E2E Agent OS 生命周期/委托/失败恢复/取消/Trace 真实链路",
        **meta, "httpE2e": True, "dbE2e": bool(db_assertions["psql_tasks_readback_ok"]),
        "browserE2e": False,
        "executionKind": "real HTTP against live Spring Boot 8083 + psql SELECT readback",
        "scope": "Agent OS routing/planning/supervisor-critic/action delegation via gateway/failure recovery/replan/cancel/trace",
        "status": "passed" if all(e2e_assertions.values()) else "failed",
        "endpoints": ["POST /agent-os/tasks", "POST /agent-os/tasks/{id}/execute",
                      "GET /agent-os/tasks/{id}", "POST /agent-os/tasks/{id}/cancel",
                      "POST /agent-os/tasks/{id}/replan", "GET /agent-os/trace",
                      "GET /agent-os/dead-letters"],
        "observed": {"approvalTaskId": approval_id, "approvalCorrelationId": approval_corr,
                     "boundTaskId": bound_id, "failedTaskId": fail_id, "cancelledTaskId": cancel_id,
                     "approvalStatus": approval_task.get("status"), "failedStatus": fail_task.get("status"),
                     "backoffs": backoff_values},
        "steps": {
            "routing": routing_cases,
            "approvalExecute": C.slim(approval_exec, max_chars=1500),
            "approvalTaskFinal": {k: approval_task.get(k) for k in ("taskId", "taskType", "status", "planVersion", "result")},
            "boundExecute": C.slim(bound_exec, max_chars=1500),
            "boundExecuteOutput": {k: exec_out.get(k) for k in ("executed", "executionMode", "boundAction", "gateway")},
            "failureRounds": fail_rounds,
            "replan1": C.slim(replan1), "replan2": C.slim(replan2), "replan3": C.slim(replan3),
            "cancel": C.slim(c_cancel), "executeAfterCancel": C.slim(c_exec2),
            "cancelCompletedRejected": C.slim(cancel_succeeded),
            "trace": C.slim(trace_api, max_chars=2500),
        },
        "dbReadback": {"tasks": task_rows, "approvalSteps": approval_db_steps,
                       "deadLetters": dead_db, "actionInvocations": inv_rows},
        "assertions": e2e_assertions,
        "notCovered": ["真实 LLM 任务成功率：本机无模型凭据，Planner 为确定性模板；本轮为确定性编排 EVAL"],
    }
    e_eval = {
        "task": TASK, "check": "E-EVAL Agent OS 确定性编排评测（真实 HTTP 结果逐条比对）", **meta,
        "status": "passed" if all(eval_assertions.values()) else "failed",
        "evalKind": "deterministic_orchestration_eval_over_real_http",
        "evaluationTarget": "routing/planning/critic/action-delegation/recovery/cancel/trace",
        "totalCases": len(eval_cases), "passedCases": passed_cases, "passRate": pass_rate,
        "cases": eval_cases, "assertions": eval_assertions,
        "measurement": "每个 case 的 expected 与本次真实 HTTP 响应/psql 回读逐字段比对；不调用外部模型",
    }
    e_trace = {
        "task": TASK, "check": "E-TRACE 每步 Span", **meta,
        "status": "passed" if all(trace_assertions.values()) else "failed",
        "endpoint": "GET /agent-os/trace?correlationId=",
        "correlationId": approval_corr,
        "httpE2e": True, "dbE2e": bool(approval_db_steps),
        "executionKind": "real HTTP GET + psql SELECT readback",
        "spans": spans, "apiResponseTaskCount": len(trace_list),
        "psqlSteps": approval_db_steps,
        "assertions": trace_assertions,
    }
    adr_exists = ADR.exists()
    persisted_states = {str(r.get("status")) for r in task_rows if isinstance(r, dict) and r.get("status")}
    http_states = set(persisted_states)
    for candidate in (approval_task, d1, d2, d3, rp1, rp2, c_exec1_data, c_cancel_data, c_exec2_data):
        if isinstance(candidate, dict) and candidate.get("status"):
            http_states.add(str(candidate.get("status")))
    e_adr = {
        "task": TASK, "status": "passed" if adr_exists else "failed",
        "generatedAt": C.now(), "runId": RUN_ID,
        "adr": "docs/adr/ADR-AGENT-001-task-state-machine.md", "adrExists": adr_exists,
        "taskStates": ["CREATED", "RUNNING", "WAITING_HUMAN", "SUCCEEDED", "FAILED", "CANCELLED"],
        "stepStates": ["PENDING", "RUNNING", "WAITING_HUMAN", "SUCCEEDED", "FAILED"],
        "runtimeObserved": {
            "taskStatesPersisted": sorted(persisted_states),
            "taskStatesSeenInHttpResponses": sorted(http_states),
            "stepStatesSeen": sorted({str(r.get("status")) for r in approval_db_steps if isinstance(r, dict) and r.get("status")}),
            "retryScheduledObserved": d1.get("retryScheduled") is True,
            "failureEscalation": fail_task.get("escalation"),
            "deadLetterReason": our_dead[0].get("reason") if our_dead else None,
        },
        "assertions": {"adr_document_present": adr_exists,
                       "observed_created_running_succeeded": {"CREATED", "RUNNING", "SUCCEEDED"}.issubset(http_states),
                       "observed_failed_and_cancelled": {"FAILED", "CANCELLED"}.issubset(http_states)},
    }

    files = [
        C.write_json(TASK, "e_e2e.json", e_e2e),
        C.write_json(TASK, "e_eval.json", e_eval),
        C.write_json(TASK, "e_trace.json", e_trace),
        C.write_json(TASK, "e_adr.json", e_adr),
    ]

    all_pass = (all(e2e_assertions.values()) and all(eval_assertions.values())
                and all(trace_assertions.values()) and all(e_adr["assertions"].values()))
    C.log(TAG, "e2e=%s eval=%s (%d/%d %.2f) trace=%s adr=%s" % (
        all(e2e_assertions.values()), all(eval_assertions.values()), passed_cases, len(eval_cases),
        pass_rate, all(trace_assertions.values()), all(e_adr["assertions"].values())))
    failed_keys = [k for k, v in {**e2e_assertions, **eval_assertions, **e_adr["assertions"]}.items() if not v]
    if failed_keys:
        C.log(TAG, "failed assertions: %s" % ",".join(failed_keys))

    if all_pass:
        C.update_summary(TASK, {
            "evidenceGrade": "E-A",
            "method": ("真实运行：对 8083 在线服务执行 Agent OS 创建/路由/规划/执行/Critic/绑定能力码经 Action 网关委托/"
                       "simulateFailure 退避重试耗尽+死信/replan 版本 2→3 与上限拒绝/cancel 中断/trace 查询，"
                       "并用 psql SELECT 回读 sys_agent_os_task/step/dead_letter 与 sys_action_invocation"
                       "（runId=%s，%s）；E-EVAL 对 %d 个真实 HTTP 结果用例逐条比对 passRate=%.2f（确定性编排评测，非 LLM）。"
                       "脚本 scripts/ai-native/live_d10601_agent_os.py" % (RUN_ID, C.now(), len(eval_cases), pass_rate)),
            "overclaim": None,
            "verifiedAt": C.now(),
            "gradedAt": C.now()[:10],
            "gradedBy": "真实运行证据升级（2026-12-25）",
            "evidenceConfidence": "high",
            "evidenceSummary": {"e_e2e": "passed", "e_eval": "passed", "e_trace": "passed", "e_adr": "passed"},
            "liveRun": {"verifiedAt": C.now(), "runId": RUN_ID, "endpoint": "/agent-os/tasks",
                        "dims": {"E2E": "passed", "EVAL": "passed", "TRACE": "passed", "ADR": "passed"}},
            "liveEvidence": {"verifiedAt": C.now(), "runId": RUN_ID, "base": C.BASE,
                             "script": "scripts/ai-native/live_d10601_agent_os.py",
                             "evidenceFiles": files,
                             "observed": {"approvalTaskId": approval_id, "boundTaskId": bound_id,
                                          "failedTaskId": fail_id, "cancelledTaskId": cancel_id,
                                          "backoffs": backoff_values, "evalPassRate": pass_rate,
                                          "evalCases": len(eval_cases)},
                             "notCovered": ["真实 LLM 任务成功率未覆盖（无模型凭据，Planner 确定性模板）；本轮 EVAL 为确定性编排评测"],
                             "assertions": {"allPassed": True}},
            "eAUpgrade": {"at": C.now(), "previousGrade": "E-B", "newGrade": "E-A",
                          "basis": "真实 HTTP 生命周期/委托/恢复/trace + 真实 psql 回读 + 确定性 EVAL 逐条比对；overclaim 所述静态字面量已替换为真实运行产物"},
        })
        C.log(TAG, "summary upgraded to E-A")
        return 0
    C.log(TAG, "assertions failed; summary NOT upgraded (stays E-B)")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
