#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-06-02 Agent 预算/退避/死信重放/取消 真实运行证据（E2E + PERF + SEC + TRACE）。

真实 HTTP（8083）：
  - 预算钳制：超上限被服务端钳制到 TOKEN_CAP=200000 / COST_CAP=100 / TIME_CAP=600000 / maxSteps=30；
    负值被钳制到下限 100 / 0.01 / 100
  - Token 预算超限：执行后自动转 WAITING_HUMAN（budgetStatus=EXCEEDED, degraded=true, escalation=budget_exceeded）
    并落 OPEN 死信 TOKEN_BUDGET_EXCEEDED；/budget 端点字段与 psql 回读一致
  - 死信重放：/dead-letters/{id}/replay 重置步骤、有限扩展预算、标记 REPLAYED、任务续跑至 SUCCEEDED
  - 时间预算超时转人工：先失败进入退避，超过 timeBudgetMs 后再次驱动触发 TIME_BUDGET_EXCEEDED -> WAITING_HUMAN
  - 重试退避：simulateFailure 触发 100ms / 200ms 指数退避，第 3 次耗尽 FAILED + human_review + RETRY_EXHAUSTED 死信
  - 取消：进行中任务取消后 execute 不再推进；已完成任务取消被拒绝
  - 性能：30 次 create + 30 次 /budget + 10 次 cancel 的真实延迟分布（p50/p95/p99/max、成功率、429 重试计数），
    以及退避/重试/死信/重放的真实计数与 psql 回读
"""
from __future__ import annotations

import json
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import live_d1_common as C  # noqa: E402

TASK = "D1-06-02"
TAG = "d10602"
SUFFIX = C.new_suffix()
RUN_ID = C.new_run_id()


def num(v, default=None):
    try:
        return float(str(v))
    except Exception:  # noqa: BLE001
        return default


def step_by_action(task: dict, action: str) -> dict:
    for s in task.get("steps") or []:
        if isinstance(s, dict) and s.get("action") == action:
            return s
    return {}


def drive_with_backoff(tok: str, task_id) -> tuple[list, list, list]:
    """按 100ms/200ms/400ms 退避窗口真实驱动同一任务至终态。"""
    responses = []
    waits = [0.0, 0.18, 0.30]
    latencies = []
    for i, w in enumerate(waits):
        if w:
            time.sleep(w)
        r = C.post("/agent-os/tasks/%s/execute" % task_id, token=tok)
        responses.append(r)
        latencies.append(r.get("ms"))
    return responses, latencies, [rs.get("data") if isinstance(rs.get("data"), dict) else {} for rs in responses]


def main() -> int:
    admin_tok = C.login_admin()
    sa_info, sa_tok = C.ensure_probe_user(admin_tok, "sa_%s" % SUFFIX, [1])
    tok = sa_tok or admin_tok
    nr_info, nr_tok = C.ensure_probe_user(tok, "nr_%s" % SUFFIX, None)
    meta = {"runId": RUN_ID, "generatedAt": C.now(), "base": C.BASE, "suffix": SUFFIX}

    created_ids = []

    # ---------------- 1) 预算钳制（超上限） ----------------
    oversized = C.post("/agent-os/tasks", {
        "taskType": "ticket", "intent": "ticket.dispatch", "goal": "预算钳制演练 %s" % SUFFIX,
        "maxSteps": 999, "inputs": {},
        "budgets": {"tokenBudget": 999999999, "costBudget": 9999.0, "timeBudgetMs": 999999999},
    }, tok)
    ov = oversized.get("data") if isinstance(oversized.get("data"), dict) else {}
    if ov.get("taskId"):
        created_ids.append(ov["taskId"])
    ov_budgets = ov.get("budgets") if isinstance(ov.get("budgets"), dict) else {}
    clamp_assertions = {
        "oversized_create_ok": C.ok(oversized),
        "token_clamped_to_cap": num(ov_budgets.get("tokenBudget")) == 200000,
        "cost_clamped_to_cap": num(ov_budgets.get("costBudget")) == 100,
        "time_clamped_to_cap": num(ov_budgets.get("timeBudgetMs")) == 600000,
    }

    # 负值钳制到下限
    negative = C.post("/agent-os/tasks", {
        "taskType": "generic", "goal": "负预算钳制演练 %s" % SUFFIX,
        "budgets": {"tokenBudget": -5, "costBudget": -1, "timeBudgetMs": -100},
    }, tok)
    nv = negative.get("data") if isinstance(negative.get("data"), dict) else {}
    if nv.get("taskId"):
        created_ids.append(nv["taskId"])
    nv_budgets = nv.get("budgets") if isinstance(nv.get("budgets"), dict) else {}
    clamp_assertions.update({
        "negative_token_clamped_to_min": num(nv_budgets.get("tokenBudget")) == 100,
        "negative_cost_clamped_to_min": num(nv_budgets.get("costBudget")) == 0.01,
        "negative_time_clamped_to_min": num(nv_budgets.get("timeBudgetMs")) == 100,
    })

    # ---------------- 2) Token 预算超限 -> WAITING_HUMAN + 死信 ----------------
    tight_create = C.post("/agent-os/tasks", {
        "taskType": "ticket", "intent": "ticket.dispatch", "goal": "预算超限演练 %s" % SUFFIX,
        "maxSteps": 5, "inputs": {},
        "budgets": {"tokenBudget": 100, "costBudget": 0.01, "timeBudgetMs": 60000},
    }, tok)
    tight = tight_create.get("data") if isinstance(tight_create.get("data"), dict) else {}
    tight_id = tight.get("taskId")
    if tight_id:
        created_ids.append(tight_id)
    tight_exec = C.post("/agent-os/tasks/%s/execute" % tight_id, token=tok) if tight_id else {}
    tight_data = tight_exec.get("data") if isinstance(tight_exec.get("data"), dict) else {}
    tight_budget = C.get("/agent-os/tasks/%s/budget" % tight_id, tok) if tight_id else {}
    tight_budget_data = tight_budget.get("data") if isinstance(tight_budget.get("data"), dict) else {}
    tight_assertions = {
        "tight_task_execute_ok": C.ok(tight_exec),
        "budget_exceeded_turns_waiting_human": tight_data.get("status") == "WAITING_HUMAN"
                                                and tight_data.get("budgetStatus") == "EXCEEDED"
                                                and tight_data.get("degraded") is True
                                                and tight_data.get("escalation") == "budget_exceeded",
        "tokens_used_exceeds_budget": num(tight_data.get("budgets", {}).get("tokensUsed")) == 400
                                      and num(tight_data.get("budgets", {}).get("tokenBudget")) == 100,
        "budget_endpoint_reflects_exceeded": C.ok(tight_budget)
                                             and tight_budget_data.get("budgetStatus") == "EXCEEDED"
                                             and num(tight_budget_data.get("tokensRemaining")) == 0
                                             and isinstance(tight_budget_data.get("steps"), list),
    }
    dead_list1 = C.get("/agent-os/dead-letters?status=OPEN", tok)
    dead1 = dead_list1.get("data") if isinstance(dead_list1.get("data"), list) else []
    tight_dead = [d for d in dead1 if isinstance(d, dict) and str(d.get("taskId")) == str(tight_id)
                  and d.get("reason") == "TOKEN_BUDGET_EXCEEDED"]
    dead_assertions = {
        "dead_letter_list_ok": C.ok(dead_list1),
        "token_budget_dead_letter_open": len(tight_dead) > 0,
    }

    # ---------------- 3) 死信重放 -> REPLAYED + 任务续跑成功 ----------------
    replay_resp = C.post("/agent-os/dead-letters/%s/replay" % (tight_dead[0].get("deadId") if tight_dead else 0), token=tok)
    replay_data = replay_resp.get("data") if isinstance(replay_resp.get("data"), dict) else {}
    tight_after = C.get("/agent-os/tasks/%s" % tight_id, tok) if tight_id else {}
    tight_after_data = tight_after.get("data") if isinstance(tight_after.get("data"), dict) else {}
    tight_budget_after = C.get("/agent-os/tasks/%s/budget" % tight_id, tok) if tight_id else {}
    tight_budget_after_data = tight_budget_after.get("data") if isinstance(tight_budget_after.get("data"), dict) else {}
    dead_list2 = C.get("/agent-os/dead-letters", tok)
    dead2 = dead_list2.get("data") if isinstance(dead_list2.get("data"), list) else []
    replayed_row = [d for d in dead2 if isinstance(d, dict)
                    and str(d.get("deadId")) == str(tight_dead[0].get("deadId") if tight_dead else -1)]
    replay_assertions = {
        "replay_http_ok": C.ok(replay_resp),
        "replay_extends_budget": num(tight_after_data.get("budgets", {}).get("tokenBudget")) > 100
                                 or num(tight_budget_after_data.get("tokenBudget")) > 100,
        "replay_task_resumes_to_succeeded": C.ok(tight_after) and tight_after_data.get("status") == "SUCCEEDED",
        "replay_dead_letter_marked_REPLAYED": bool(replayed_row)
                                               and replayed_row[0].get("status") == "REPLAYED"
                                               and replayed_row[0].get("replayedAt") is not None,
        "replayed_rows_counted": isinstance(dead2, list) and C.ok(dead_list2),
    }

    # ---------------- 4) 时间预算超时转人工 ----------------
    time_create = C.post("/agent-os/tasks", {
        "taskType": "generic", "intent": "live.timeout.drill",
        "goal": "时间预算超时演练 %s" % SUFFIX,
        "inputs": {"simulateFailure": True},
        "budgets": {"tokenBudget": 8000, "costBudget": 1.0, "timeBudgetMs": 800},
    }, tok)
    time_task = time_create.get("data") if isinstance(time_create.get("data"), dict) else {}
    time_id = time_task.get("taskId")
    if time_id:
        created_ids.append(time_id)
    t_exec1 = C.post("/agent-os/tasks/%s/execute" % time_id, token=tok) if time_id else {}
    t_data1 = t_exec1.get("data") if isinstance(t_exec1.get("data"), dict) else {}
    time.sleep(1.2)
    t_exec2 = C.post("/agent-os/tasks/%s/execute" % time_id, token=tok) if time_id else {}
    t_data2 = t_exec2.get("data") if isinstance(t_exec2.get("data"), dict) else {}
    dead_list3 = C.get("/agent-os/dead-letters?status=OPEN", tok)
    dead3 = dead_list3.get("data") if isinstance(dead_list3.get("data"), list) else []
    time_dead = [d for d in dead3 if isinstance(d, dict) and str(d.get("taskId")) == str(time_id)
                 and d.get("reason") == "TIME_BUDGET_EXCEEDED"]
    time_assertions = {
        "time_budget_first_drive_starts_timer": C.ok(t_exec1)
                                                 and (t_data1.get("retryScheduled") is True
                                                      or (t_data1.get("status") == "WAITING_HUMAN"
                                                          and t_data1.get("budgetStatus") == "EXCEEDED")),
        "timeout_turns_waiting_human_degraded": C.ok(t_exec2) and t_data2.get("status") == "WAITING_HUMAN"
                                                 and t_data2.get("budgetStatus") == "EXCEEDED"
                                                 and t_data2.get("degraded") is True
                                                 and t_data2.get("escalation") == "budget_exceeded",
        "time_budget_dead_letter_open": len(time_dead) > 0,
    }

    # ---------------- 5) 重试退避 100/200 + 重试耗尽死信 ----------------
    backoff_create = C.post("/agent-os/tasks", {
        "taskType": "generic", "intent": "live.backoff.drill",
        "goal": "指数退避演练 %s" % SUFFIX,
        "inputs": {"simulateFailure": True}, "budgets": {},
    }, tok)
    backoff_task = backoff_create.get("data") if isinstance(backoff_create.get("data"), dict) else {}
    backoff_id = backoff_task.get("taskId")
    if backoff_id:
        created_ids.append(backoff_id)
    if backoff_id:
        b_resps, b_latencies, b_datas = drive_with_backoff(tok, backoff_id)
    else:
        b_resps, b_latencies, b_datas = [], [], []
    b_r1, b_r2, b_r3 = (b_datas + [{}, {}, {}])[:3]
    s_r1 = step_by_action(b_r1, "execute")
    s_r2 = step_by_action(b_r2, "execute")
    s_r3 = step_by_action(b_r3, "execute")
    backoff_obs = [int(num(s_r1.get("backoffMs"), 0)), int(num(s_r2.get("backoffMs"), 0))]
    attempts_obs = [int(num(s_r1.get("attempt"), 0)), int(num(s_r2.get("attempt"), 0)), int(num(s_r3.get("attempt"), 0))]
    dead_list4 = C.get("/agent-os/dead-letters?status=OPEN", tok)
    dead4 = dead_list4.get("data") if isinstance(dead_list4.get("data"), list) else []
    retry_dead = [d for d in dead4 if isinstance(d, dict) and str(d.get("taskId")) == str(backoff_id)
                  and d.get("reason") == "RETRY_EXHAUSTED"]
    backoff_assertions = {
        "backoff_first_drive_returns_retry_scheduled": b_r1.get("status") == "RUNNING"
                                                       and b_r1.get("retryScheduled") is True
                                                       and str(s_r1.get("attempt")) == "1",
        "backoff_second_drive_returns_retry_scheduled": b_r2.get("retryScheduled") is True
                                                        and str(s_r2.get("attempt")) == "2",
        "backoff_values_100_then_200": backoff_obs == [100, 200],
        "attempts_observed_1_2_3": attempts_obs == [1, 2, 3],
        "third_drive_failed_human_review": b_r3.get("status") == "FAILED"
                                           and b_r3.get("escalation") == "human_review"
                                           and s_r3.get("status") == "FAILED"
                                           and "simulated_tool_failure" in str(s_r3.get("error")),
        "retry_exhausted_dead_letter_open_attempts_3": len(retry_dead) > 0
                                                       and str(retry_dead[0].get("attempts")) == "3",
        "execute_drives_non_blocking": all(isinstance(ms, (int, float)) and ms < 1000 for ms in b_latencies),
    }

    # ---------------- 6) 取消 ----------------
    cancel_create = C.post("/agent-os/tasks", {
        "taskType": "generic", "intent": "live.cancel.drill",
        "goal": "取消演练 %s" % SUFFIX,
        "inputs": {"simulateFailure": True}, "budgets": {},
    }, tok)
    cancel_task = cancel_create.get("data") if isinstance(cancel_create.get("data"), dict) else {}
    cancel_id = cancel_task.get("taskId")
    if cancel_id:
        created_ids.append(cancel_id)
    c_exec1 = C.post("/agent-os/tasks/%s/execute" % cancel_id, token=tok) if cancel_id else {}
    c_exec1_data = c_exec1.get("data") if isinstance(c_exec1.get("data"), dict) else {}
    c_cancel = C.post("/agent-os/tasks/%s/cancel" % cancel_id, token=tok) if cancel_id else {}
    c_cancel_data = c_cancel.get("data") if isinstance(c_cancel.get("data"), dict) else {}
    c_exec2 = C.post("/agent-os/tasks/%s/execute" % cancel_id, token=tok) if cancel_id else {}
    c_exec2_data = c_exec2.get("data") if isinstance(c_exec2.get("data"), dict) else {}

    done_create = C.post("/agent-os/tasks", {
        "taskType": "generic", "goal": "完成后取消演练 %s" % SUFFIX, "inputs": {}, "budgets": {},
    }, tok)
    done_task = done_create.get("data") if isinstance(done_create.get("data"), dict) else {}
    done_id = done_task.get("taskId")
    if done_id:
        created_ids.append(done_id)
    done_exec = C.post("/agent-os/tasks/%s/execute" % done_id, token=tok) if done_id else {}
    done_exec_data = done_exec.get("data") if isinstance(done_exec.get("data"), dict) else {}
    done_cancel = C.post("/agent-os/tasks/%s/cancel" % done_id, token=tok) if done_id else {}
    cancel_assertions = {
        "cancel_running_task_ok": C.ok(c_cancel) and c_cancel_data.get("status") == "CANCELLED",
        "execute_after_cancel_noop": C.ok(c_exec2) and c_exec2_data.get("status") == "CANCELLED"
                                     and not any(s.get("status") == "RUNNING"
                                                 for s in (c_exec2_data.get("steps") or []) if isinstance(s, dict)),
        "completed_task_succeeded_before_cancel": C.ok(done_exec) and done_exec_data.get("status") == "SUCCEEDED",
        "cancel_completed_task_rejected": C.rejected(done_cancel)
                                           and "AGENT_CANCEL_FORBIDDEN" in str(done_cancel.get("msg")),
    }

    # ---------------- 7) E-SEC：无角色用户越权 + 预算不能放大 ----------------
    sec_attempts = []
    if nr_tok:
        r = C.post("/agent-os/tasks", {
            "taskType": "generic", "goal": "越权创建 %s" % SUFFIX, "budgets": {},
        }, nr_tok)
        sec_attempts.append({"name": "roleless_user_create_task", "rejected": C.rejected(r), "response": C.slim(r)})
        r = C.get("/agent-os/tasks", nr_tok)
        sec_attempts.append({"name": "roleless_user_list_tasks", "rejected": C.rejected(r), "response": C.slim(r)})
        r = C.get("/agent-os/dead-letters", nr_tok)
        sec_attempts.append({"name": "roleless_user_dead_letters", "rejected": C.rejected(r), "response": C.slim(r)})
    else:
        for name in ("roleless_user_create_task", "roleless_user_list_tasks", "roleless_user_dead_letters"):
            sec_attempts.append({"name": name, "rejected": False, "note": "no roleless token"})
    sec_assertions = {
        "all_roleless_attempts_rejected": all(a["rejected"] for a in sec_attempts),
        "budget_cannot_be_enlarged_beyond_caps": clamp_assertions["token_clamped_to_cap"]
                                                 and clamp_assertions["cost_clamped_to_cap"]
                                                 and clamp_assertions["time_clamped_to_cap"],
        "negative_budget_still_bounded": clamp_assertions["negative_token_clamped_to_min"]
                                         and clamp_assertions["negative_cost_clamped_to_min"]
                                         and clamp_assertions["negative_time_clamped_to_min"],
    }

    # ---------------- 8) E-PERF：真实延迟分布 + 调用计数 ----------------
    perf_create_lat, perf_create_fail = [], []
    perf_budget_lat, perf_budget_fail = [], []
    perf_task_ids = []
    rl_retries = 0
    perf_prefix = "live-perf-%s" % SUFFIX
    for i in range(30):
        rc = C.post("/agent-os/tasks", {
            "taskType": "generic", "goal": "%s-%02d" % (perf_prefix, i), "inputs": {}, "budgets": {},
        }, tok, pace=0.13)
        rl_retries += rc.get("rateLimit429", 0)
        if C.ok(rc) and isinstance(rc.get("data"), dict) and rc["data"].get("taskId"):
            perf_create_lat.append(float(rc.get("ms") or 0.0))
            perf_task_ids.append(rc["data"]["taskId"])
        else:
            perf_create_fail.append({"i": i, "http": rc.get("http"), "code": rc.get("code"), "msg": rc.get("msg")})
        tid = rc["data"].get("taskId") if isinstance(rc.get("data"), dict) else None
        if tid:
            rb = C.get("/agent-os/tasks/%s/budget" % tid, tok, pace=0.13)
            rl_retries += rb.get("rateLimit429", 0)
            if C.ok(rb) and isinstance(rb.get("data"), dict) and str(rb["data"].get("taskId")) == str(tid):
                perf_budget_lat.append(float(rb.get("ms") or 0.0))
            else:
                perf_budget_fail.append({"i": i, "taskId": tid, "http": rb.get("http"),
                                         "code": rb.get("code"), "msg": rb.get("msg")})
        else:
            perf_budget_fail.append({"i": i, "reason": "no taskId from create"})
    perf_cancel_lat, perf_cancel_fail = [], []
    for tid in perf_task_ids[:10]:
        rcan = C.post("/agent-os/tasks/%s/cancel" % tid, token=tok, pace=0.13)
        rl_retries += rcan.get("rateLimit429", 0)
        if C.ok(rcan) and isinstance(rcan.get("data"), dict) and rcan["data"].get("status") == "CANCELLED":
            perf_cancel_lat.append(float(rcan.get("ms") or 0.0))
        else:
            perf_cancel_fail.append({"taskId": tid, "http": rcan.get("http"), "code": rcan.get("code"),
                                     "msg": rcan.get("msg")})

    create_stats = C.percentiles(perf_create_lat)
    budget_stats = C.percentiles(perf_budget_lat)
    cancel_stats = C.percentiles(perf_cancel_lat)
    perf_assertions = {
        "perf_30_create_success": len(perf_create_lat) == 30,
        "perf_30_budget_success": len(perf_budget_lat) == 30,
        "perf_10_cancel_success": len(perf_cancel_lat) == 10,
        "perf_zero_failures": not perf_create_fail and not perf_budget_fail and not perf_cancel_fail,
        "perf_latencies_measured": create_stats["p95"] is not None and budget_stats["p95"] is not None
                                   and cancel_stats["p95"] is not None,
        "backoff_counts_observed": backoff_obs == [100, 200] and attempts_obs == [1, 2, 3],
        "dead_letter_counts_observed": len(tight_dead) == 1 and len(time_dead) == 1 and len(retry_dead) == 1,
        "replay_counted": C.ok(replay_resp) and len(replayed_row) == 1 and replayed_row[0].get("status") == "REPLAYED",
    }

    # ---------------- psql 回读 ----------------
    key_ids = [x for x in [ov.get("taskId"), nv.get("taskId"), tight_id, time_id, backoff_id,
                           cancel_id, done_id] if x]
    ids_sql = ",".join(str(x) for x in key_ids) or "0"
    tasks_sql = C.psql_json(
        "select coalesce(json_agg(t order by t.task_id), '[]'::json) from ("
        "select task_id, task_type, goal, status, max_steps, token_budget, tokens_used, cost_budget, cost_used, "
        "time_budget_ms, budget_status, degraded, escalation, "
        "to_char(started_at,'YYYY-MM-DD HH24:MI:SS') as started_at, "
        "to_char(deadline_at,'YYYY-MM-DD HH24:MI:SS') as deadline_at "
        "from sys_agent_os_task where task_id in (" + ids_sql + ")) t")
    task_rows = tasks_sql.get("rows") if isinstance(tasks_sql.get("rows"), list) else []
    by_id = {str(r.get("task_id")): r for r in task_rows if isinstance(r, dict)}
    dead_sql = C.psql_json(
        "select coalesce(json_agg(t order by t.dead_id), '[]'::json) from ("
        "select dead_id, task_id, reason, attempts, status, "
        "to_char(created_at,'YYYY-MM-DD HH24:MI:SS') as created_at, "
        "to_char(replayed_at,'YYYY-MM-DD HH24:MI:SS') as replayed_at "
        "from sys_agent_os_dead_letter where task_id in (" + ids_sql + ")) t")
    dead_rows = dead_sql.get("rows") if isinstance(dead_sql.get("rows"), list) else []
    dead_by_reason = {}
    for r in dead_rows:
        if isinstance(r, dict):
            dead_by_reason.setdefault(str(r.get("reason")), []).append(r)
    perf_count_sql = C.psql_json(
        "select coalesce(json_agg(t), '[]'::json) from ("
        "select count(*) as cnt from sys_agent_os_task where goal like '" + perf_prefix + "%') t")
    perf_db_count = 0
    if isinstance(perf_count_sql.get("rows"), list) and perf_count_sql["rows"]:
        perf_db_count = int(perf_count_sql["rows"][0].get("cnt") or 0)
    db_assertions = {
        "psql_tasks_readback_ok": tasks_sql.get("ok") is True and len(task_rows) >= 7,
        "psql_oversized_clamped_max_steps_30": int(by_id.get(str(ov.get("taskId")), {}).get("max_steps") or 0) == 30
                                              and int(by_id.get(str(ov.get("taskId")), {}).get("token_budget") or 0) == 200000,
        "psql_tight_replayed_succeeded": by_id.get(str(tight_id), {}).get("status") == "SUCCEEDED",
        "psql_timeout_task_waiting_human_degraded": by_id.get(str(time_id), {}).get("status") == "WAITING_HUMAN"
                                                     and by_id.get(str(time_id), {}).get("budget_status") == "EXCEEDED"
                                                     and by_id.get(str(time_id), {}).get("degraded") is True,
        "psql_backoff_task_failed": by_id.get(str(backoff_id), {}).get("status") == "FAILED"
                                    and by_id.get(str(backoff_id), {}).get("escalation") == "human_review",
        "psql_cancel_task_cancelled": by_id.get(str(cancel_id), {}).get("status") == "CANCELLED",
        "psql_done_task_succeeded": by_id.get(str(done_id), {}).get("status") == "SUCCEEDED",
        "psql_dead_letters_three_reasons": dead_sql.get("ok") is True
                                           and bool(dead_by_reason.get("TOKEN_BUDGET_EXCEEDED"))
                                           and bool(dead_by_reason.get("TIME_BUDGET_EXCEEDED"))
                                           and bool(dead_by_reason.get("RETRY_EXHAUSTED")),
        "psql_token_dead_letter_replayed": bool(dead_by_reason.get("TOKEN_BUDGET_EXCEEDED"))
                                           and dead_by_reason["TOKEN_BUDGET_EXCEEDED"][0].get("status") == "REPLAYED"
                                           and dead_by_reason["TOKEN_BUDGET_EXCEEDED"][0].get("replayed_at") is not None,
        "psql_perf_30_tasks_persisted": perf_count_sql.get("ok") is True and perf_db_count == 30,
    }

    e2e_assertions = {**clamp_assertions, **tight_assertions, **dead_assertions, **replay_assertions,
                      **time_assertions, **backoff_assertions, **cancel_assertions, **db_assertions}
    e_e2e = {
        "task": TASK, "check": "E-E2E 预算/退避/重试耗尽/死信重放/超时转人工/取消 真实链路",
        **meta, "httpE2e": True, "dbE2e": bool(db_assertions["psql_tasks_readback_ok"]),
        "browserE2e": False,
        "executionKind": "real HTTP against live Spring Boot 8083 + psql SELECT readback",
        "scope": "agent budget clamp/exceeded degrade/dead-letter replay/time-budget timeout to human/retry backoff/cancel",
        "status": "passed" if all(e2e_assertions.values()) else "failed",
        "endpoints": ["POST /agent-os/tasks", "POST /agent-os/tasks/{id}/execute",
                      "POST /agent-os/tasks/{id}/cancel", "GET /agent-os/tasks/{id}/budget",
                      "GET /agent-os/dead-letters", "POST /agent-os/dead-letters/{deadId}/replay"],
        "steps": {
            "oversizedBudget": C.slim(oversized),
            "negativeBudget": C.slim(negative),
            "tightBudgetExecute": C.slim(tight_exec),
            "tightBudgetEndpoint": C.slim(tight_budget),
            "deadLettersBeforeReplay": tight_dead[:1],
            "replay": C.slim(replay_resp, max_chars=1200),
            "tightTaskAfterReplay": C.slim(tight_after, max_chars=1200),
            "timeBudgetDrive1": C.slim(t_exec1),
            "timeBudgetDrive2": C.slim(t_exec2),
            "backoffDrive1": C.slim(b_resps[0] if b_resps else {}),
            "backoffDrive2": C.slim(b_resps[1] if len(b_resps) > 1 else {}),
            "backoffDrive3": C.slim(b_resps[2] if len(b_resps) > 2 else {}),
            "cancelRunning": C.slim(c_cancel),
            "executeAfterCancel": C.slim(c_exec2),
            "cancelCompletedRejected": C.slim(done_cancel),
        },
        "observed": {
            "clampedBudgets": {"tokenBudget": ov_budgets.get("tokenBudget"),
                               "costBudget": ov_budgets.get("costBudget"),
                               "timeBudgetMs": ov_budgets.get("timeBudgetMs")},
            "backoffMsObserved": backoff_obs, "attemptsObserved": attempts_obs,
            "driveLatenciesMs": b_latencies,
            "tightTaskId": tight_id, "timeBudgetTaskId": time_id,
            "backoffTaskId": backoff_id, "cancelTaskId": cancel_id, "doneTaskId": done_id,
        },
        "dbReadback": {"tasks": task_rows, "deadLetters": dead_rows, "perfTaskCount": perf_db_count},
        "assertions": e2e_assertions,
    }
    e_perf = {
        "task": TASK, "check": "E-PERF Agent 预算/取消真实延迟分布与退避/死信计数", **meta,
        "status": "passed" if all(perf_assertions.values()) else "failed",
        "scope": "real HTTP against live 8083: 30 createTask + 30 budget GET + 10 cancel latency distribution; "
                 "retry backoff 100/200ms and dead-letter/replay counts",
        "samples": {
            "create": {"requested": 30, "success": len(perf_create_lat), "failures": perf_create_fail[:5],
                       "latencyMs": create_stats},
            "budget": {"requested": 30, "success": len(perf_budget_lat), "failures": perf_budget_fail[:5],
                       "latencyMs": budget_stats},
            "cancel": {"requested": 10, "success": len(perf_cancel_lat), "failures": perf_cancel_fail[:5],
                       "latencyMs": cancel_stats},
        },
        "counters": {
            "backoffMsObserved": backoff_obs, "attemptsObserved": attempts_obs,
            "deadLetters": {"TOKEN_BUDGET_EXCEEDED": len(tight_dead), "TIME_BUDGET_EXCEEDED": len(time_dead),
                            "RETRY_EXHAUSTED": len(retry_dead)},
            "replayCount": 1 if C.ok(replay_resp) else 0,
            "perfTasksPersisted": perf_db_count,
            "tokensUsedTightTask": num(tight_after_data.get("budgets", {}).get("tokensUsed")),
        },
        "rateLimit": {"source": "UserQuotaInterceptor 单用户令牌桶", "retry429": rl_retries,
                      "pacing": "请求间隔 >=130ms；429 按 Retry-After:1 退避重试并计数"},
        "measurement": "逐次真实调用记录客户端耗时，分位为本次样本实测；计数来自真实响应与 psql 回读",
        "assertions": perf_assertions,
    }
    e_sec = {
        "task": TASK, "check": "E-SEC 预算绕过与未授权访问", **meta,
        "status": "passed" if all(sec_assertions.values()) else "failed",
        "attempts": sec_attempts,
        "budgetClamp": {**clamp_assertions},
        "assertions": sec_assertions,
        "probeUsers": {"roleless": nr_info},
        "measurement": "真实 HTTP 传入超上限/负值预算校验服务端钳制，无角色用户调用 Agent OS 管理端点验证拒绝",
    }
    step_fields_sql = C.psql_json(
        "select coalesce(json_agg(t order by t.step_id), '[]'::json) from ("
        "select step_id, task_id, step_key, action, status, attempt, backoff_ms, timeout_ms, tokens_used, cost_used "
        "from sys_agent_os_step where task_id in (" + ids_sql + ")) t")
    step_rows = step_fields_sql.get("rows") if isinstance(step_fields_sql.get("rows"), list) else []
    e_trace = {
        "task": TASK, "check": "E-TRACE 预算计数/退避字段与 psql 回读", **meta,
        "status": "passed" if (tasks_sql.get("ok") and step_fields_sql.get("ok")) else "failed",
        "httpE2e": True, "dbE2e": bool(tasks_sql.get("ok")),
        "executionKind": "real HTTP responses + psql SELECT readback",
        "taskFieldsObserved": ["token_budget", "tokens_used", "cost_budget", "cost_used", "time_budget_ms",
                               "deadline_at", "budget_status", "degraded", "max_steps"],
        "stepFieldsObserved": ["attempt", "backoff_ms", "timeout_ms", "tokens_used", "cost_used"],
        "budgetEndpoint": "GET /agent-os/tasks/{taskId}/budget",
        "budgetEndpointResponse": C.slim(tight_budget),
        "psqlTasks": task_rows,
        "psqlSteps": step_rows[:30],
        "assertions": {"tasks_have_budget_columns": bool(task_rows) and all(
            "token_budget" in r and "budget_status" in r and "degraded" in r for r in task_rows if isinstance(r, dict)),
            "steps_have_backoff_and_timeout_columns": bool(step_rows) and all(
                "backoff_ms" in r and "timeout_ms" in r for r in step_rows if isinstance(r, dict)),
            "overSized_budget_db_capped": int(by_id.get(str(ov.get("taskId")), {}).get("token_budget") or 0) == 200000},
    }

    files = [
        C.write_json(TASK, "e_e2e.json", e_e2e),
        C.write_json(TASK, "e_perf.json", e_perf),
        C.write_json(TASK, "e_sec.json", e_sec),
        C.write_json(TASK, "e_trace.json", e_trace),
    ]

    all_pass = (all(e2e_assertions.values()) and all(perf_assertions.values())
                and all(sec_assertions.values()) and all(e_trace["assertions"].values()))
    C.log(TAG, "e2e=%s perf=%s sec=%s trace=%s" % (
        all(e2e_assertions.values()), all(perf_assertions.values()),
        all(sec_assertions.values()), all(e_trace["assertions"].values())))
    C.log(TAG, "perf create n=%d p50=%s p95=%s max=%s ; budget p50=%s p95=%s max=%s ; cancel p50=%s p95=%s max=%s ; backoff=%s attempts=%s" % (
        create_stats["count"], create_stats["p50"], create_stats["p95"], create_stats["max"],
        budget_stats["p50"], budget_stats["p95"], budget_stats["max"],
        cancel_stats["p50"], cancel_stats["p95"], cancel_stats["max"],
        backoff_obs, attempts_obs))
    failed = [k for k, v in {**e2e_assertions, **perf_assertions, **sec_assertions,
                             **e_trace["assertions"]}.items() if not v]
    if failed:
        C.log(TAG, "failed assertions: %s" % ",".join(failed))

    if all_pass:
        C.update_summary(TASK, {
            "evidenceGrade": "E-A",
            "method": ("真实运行：对 8083 在线服务执行 Agent OS 预算钳制/Token 超限降级/时间预算超时转人工/"
                       "100ms→200ms 退避与重试耗尽/死信重放/取消真实 HTTP 流程，并用 psql SELECT 回读 "
                       "sys_agent_os_task/step/dead_letter；性能为 30 次 create + 30 次 /budget + 10 次 cancel 的"
                       "真实延迟分布与退避/死信计数（runId=%s，%s）。脚本 scripts/ai-native/live_d10602_agent_budget.py"
                       % (RUN_ID, C.now())),
            "overclaim": None,
            "verifiedAt": C.now(),
            "gradedAt": C.now()[:10],
            "gradedBy": "真实运行证据升级（2026-12-25）",
            "evidenceConfidence": "high",
            "evidenceSummary": {"e_e2e": "passed", "e_perf": "passed", "e_sec": "passed", "e_trace": "passed"},
            "liveRun": {"verifiedAt": C.now(), "runId": RUN_ID, "endpoint": "/agent-os/tasks",
                        "dims": {"E2E": "passed", "PERF": "passed", "SEC": "passed", "TRACE": "passed"}},
            "liveEvidence": {"verifiedAt": C.now(), "runId": RUN_ID, "base": C.BASE,
                             "script": "scripts/ai-native/live_d10602_agent_budget.py",
                             "evidenceFiles": files,
                             "observed": {
                                 "backoffMsObserved": backoff_obs, "attemptsObserved": attempts_obs,
                                 "perfCreate": create_stats, "perfBudget": budget_stats, "perfCancel": cancel_stats,
                                 "deadLetters": {"TOKEN_BUDGET_EXCEEDED": len(tight_dead),
                                                 "TIME_BUDGET_EXCEEDED": len(time_dead),
                                                 "RETRY_EXHAUSTED": len(retry_dead)},
                                 "replayed": bool(replayed_row and replayed_row[0].get("status") == "REPLAYED"),
                                 "perfTasksPersisted": perf_db_count},
                             "notCovered": ["真实模型 token/成本计量未覆盖：当前按动作名估算，本机无模型凭据"],
                             "knownIssues": ["代码复核发现 budgetFallback 将任务置 WAITING_HUMAN 但未把挂起步骤置 WAITING_HUMAN，"
                                             "/resume 可能报 AGENT_NO_WAITING_STEP；本轮以死信重放作为恢复路径，未把 /resume 计入断言"],
                             "assertions": {"allPassed": True}},
            "eAUpgrade": {"at": C.now(), "previousGrade": "E-B", "newGrade": "E-A",
                          "basis": "真实 HTTP 预算/退避/死信重放/取消全流程 + psql 回读 + 真实延迟分布与计数测量"},
        })
        C.log(TAG, "summary upgraded to E-A")
        return 0
    C.log(TAG, "assertions failed; summary NOT upgraded (stays E-B)")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
