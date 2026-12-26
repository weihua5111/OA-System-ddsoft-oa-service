#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-05-01 Policy Kernel 真实运行证据（PERF + E2E/CONTRACT/TRACE/SEC/UNIT）。

对 8083 在线 Spring Boot 服务执行真实 HTTP：
  - 策略生命周期：创建(越权注入 DRAFT 校验) -> submit -> 双人审批(自审/同人拒绝) -> ACTIVE
  - DSL 全运算符真实决策（8 个运算符命中/逐项破坏）
  - 能力令牌 /tokens/verify 绑定 action/resource 校验
  - 决策日志 GET /policy/kernel/decisions + psql 只读回读
  - 性能：30 次合法 decide + 10 次非法输入拒绝，记录 p50/p95/p99/max 与错误/拒绝计数
  - 冲突检测、回滚、权限红队、真实 surefire 单测报告读取
全部数值来自本次真实请求/响应与 psql 回读，断言全部为本次计算。
"""
from __future__ import annotations

import json
import sys
import time
import urllib.parse

sys.path.insert(0, str(__import__("pathlib").Path(__file__).resolve().parent))
import live_d1_common as C  # noqa: E402

TASK = "D1-05-01"
TAG = "d10501"
SUFFIX = C.new_suffix()
RUN_ID = C.new_run_id()

DSL_ALL_OPS = [
    {"fact": "amount", "op": "GTE", "value": 1000},
    {"fact": "deptId", "op": "IN", "value": [103, 104]},
    {"fact": "title", "op": "CONTAINS", "value": "采购"},
    {"fact": "approver", "op": "EXISTS"},
    {"fact": "riskLevel", "op": "NE", "value": "L4"},
    {"fact": "channel", "op": "NOT_IN", "value": ["black"]},
    {"fact": "flag", "op": "EQ", "value": "yes"},
    {"fact": "limit", "op": "LTE", "value": 5000},
]
DSL_GOOD_FACTS = {
    "amount": 1500, "deptId": 103, "title": "季度采购复盘", "approver": "alice",
    "riskLevel": "L2", "channel": "oa", "flag": "yes", "limit": 5000,
}


def bad_facts(variant: str) -> dict:
    f = dict(DSL_GOOD_FACTS)
    if variant == "GTE":
        f["amount"] = 999
    elif variant == "IN":
        f["deptId"] = 105
    elif variant == "CONTAINS":
        f["title"] = "季度复盘"
    elif variant == "EXISTS":
        f.pop("approver", None)
    elif variant == "NE":
        f["riskLevel"] = "L4"
    elif variant == "NOT_IN":
        f["channel"] = "black"
    elif variant == "EQ":
        f["flag"] = "no"
    elif variant == "LTE":
        f["limit"] = 5001
    return f


def main() -> int:
    admin_tok = C.login_admin()
    # 用独立 superadmin 探针账号承载本轮请求，避免与其他并行任务共享 admin 单用户令牌桶
    sa_info, sa_tok = C.ensure_probe_user(admin_tok, "sa_%s" % SUFFIX, [1])
    ops_tok = sa_tok or admin_tok
    meta = {"runId": RUN_ID, "generatedAt": C.now(), "base": C.BASE, "suffix": SUFFIX}
    action = "live.policy.%s" % SUFFIX
    allow_code = "live.allow.%s" % SUFFIX
    deny_code = "live.deny.%s" % SUFFIX

    user_a, tok_a = C.ensure_probe_user(ops_tok, "la_%s" % SUFFIX, [3])
    user_b, tok_b = C.ensure_probe_user(ops_tok, "lb_%s" % SUFFIX, [3])
    user_nr, tok_nr = C.ensure_probe_user(ops_tok, "lnr_%s" % SUFFIX, None)
    users_ready = bool(tok_a and tok_b and tok_nr)

    # ---------------- E2E / CONTRACT: 生命周期 ----------------
    lifecycle = []
    create_allow = C.post("/policy/kernel/policies", {
        "code": allow_code, "version": "1.0.0", "priority": 100, "effect": "ALLOW",
        "dsl": {"actions": [action], "conditions": DSL_ALL_OPS, "obligations": {"requireHitl": True}},
        "status": "ACTIVE", "approvedBy1": 1, "approvedBy2": 1,
    }, ops_tok)
    lifecycle.append({"step": "createDraft_with_injected_status_and_approvers", "response": C.slim(create_allow)})
    cdata = create_allow.get("data") if isinstance(create_allow.get("data"), dict) else {}
    create_ok = C.ok(create_allow) and cdata.get("status") == "DRAFT" \
        and cdata.get("approvedBy1") is None and cdata.get("approvedBy2") is None

    submit = C.post("/policy/kernel/policies/%s/1.0.0/submit" % allow_code, token=ops_tok)
    lifecycle.append({"step": "submit", "response": C.slim(submit)})
    submit_ok = C.ok(submit) and isinstance(submit.get("data"), dict) and submit["data"].get("status") == "PENDING_APPROVAL"

    approve_self = C.post("/policy/kernel/policies/%s/1.0.0/approve" % allow_code, token=ops_tok)
    lifecycle.append({"step": "approve_by_creator_should_reject", "response": C.slim(approve_self)})
    self_rejected = C.rejected(approve_self) and "DUAL_APPROVAL" in str(approve_self.get("msg"))

    approve_a1 = C.post("/policy/kernel/policies/%s/1.0.0/approve" % allow_code, token=tok_a)
    lifecycle.append({"step": "approve_first_distinct_approver_A", "response": C.slim(approve_a1)})
    first_ok = C.ok(approve_a1) and isinstance(approve_a1.get("data"), dict) \
        and approve_a1["data"].get("status") == "PENDING_APPROVAL" \
        and approve_a1["data"].get("approvedBy1") is not None

    approve_a2 = C.post("/policy/kernel/policies/%s/1.0.0/approve" % allow_code, token=tok_a)
    lifecycle.append({"step": "approve_same_approver_A_again_should_reject", "response": C.slim(approve_a2)})
    same_rejected = C.rejected(approve_a2) and "DUAL_APPROVAL" in str(approve_a2.get("msg"))

    approve_b = C.post("/policy/kernel/policies/%s/1.0.0/approve" % allow_code, token=tok_b)
    lifecycle.append({"step": "approve_second_distinct_approver_B_activates", "response": C.slim(approve_b)})
    active_allow = C.ok(approve_b) and isinstance(approve_b.get("data"), dict) \
        and approve_b["data"].get("status") == "ACTIVE"

    # ---------------- DSL 全运算符真实决策 ----------------
    dsl_cases = []
    dsl_assertions = {}
    good_decide = None
    token_value = None
    if active_allow:
        good_decide = C.post("/policy/kernel/decide", {
            "action": action, "resourceType": "LiveProbe", "resourceId": "r-good",
            "correlationId": "live-%s-dsl-good" % RUN_ID, "facts": DSL_GOOD_FACTS,
        }, ops_tok)
        dsl_cases.append({"case": "all_ops_match", "facts": DSL_GOOD_FACTS, "response": C.slim(good_decide)})
        gd = good_decide.get("data") if isinstance(good_decide.get("data"), dict) else {}
        dsl_assertions["all_ops_match_ALLOW"] = C.ok(good_decide) and gd.get("decision") == "ALLOW"
        dsl_assertions["policy_version_recorded"] = gd.get("policy") == "%s@1.0.0" % allow_code
        dsl_assertions["obligations_merged"] = isinstance(gd.get("obligations"), dict) \
            and gd["obligations"].get("dataScope") == "ALL" \
            and gd["obligations"].get("requireHitl") is True \
            and isinstance(gd["obligations"].get("maskFields"), list)
        dsl_assertions["capability_token_issued"] = isinstance(gd.get("capabilityToken"), str) \
            and gd["capabilityToken"].startswith("cap_") and len(gd["capabilityToken"]) > 20
        token_value = gd.get("capabilityToken")
        for variant in ("GTE", "IN", "CONTAINS", "EXISTS", "NE", "NOT_IN", "EQ", "LTE"):
            f = bad_facts(variant)
            resp = C.post("/policy/kernel/decide", {
                "action": action, "resourceType": "LiveProbe", "resourceId": "r-%s" % variant,
                "correlationId": "live-%s-dsl-%s" % (RUN_ID, variant), "facts": f,
            }, ops_tok)
            dsl_cases.append({"case": "violate_" + variant, "facts": f, "response": C.slim(resp)})
            rd = resp.get("data") if isinstance(resp.get("data"), dict) else {}
            dsl_assertions["violate_%s_DENY" % variant] = C.ok(resp) and rd.get("decision") == "DENY"
    else:
        for k in ("all_ops_match_ALLOW", "policy_version_recorded", "obligations_merged",
                  "capability_token_issued"):
            dsl_assertions[k] = False
        for variant in ("GTE", "IN", "CONTAINS", "EXISTS", "NE", "NOT_IN", "EQ", "LTE"):
            dsl_assertions["violate_%s_DENY" % variant] = False

    # ---------------- 能力令牌 verify ----------------
    token_assertions = {"token_issue_ok": bool(token_value)}
    if token_value:
        v_ok = C.post("/policy/kernel/tokens/verify", {
            "token": token_value, "action": action, "resourceId": "r-good"}, ops_tok)
        v_bad_action = C.post("/policy/kernel/tokens/verify", {
            "token": token_value, "action": action + ".other", "resourceId": "r-good"}, ops_tok)
        v_bad_res = C.post("/policy/kernel/tokens/verify", {
            "token": token_value, "action": action, "resourceId": "r-other"}, ops_tok)
        token_verify = {"matching": C.slim(v_ok), "wrongAction": C.slim(v_bad_action),
                        "wrongResource": C.slim(v_bad_res)}
        token_assertions["token_valid_for_bound_action_resource"] = C.ok(v_ok) and isinstance(v_ok.get("data"), dict) and v_ok["data"].get("valid") is True
        token_assertions["token_rejected_wrong_action"] = C.ok(v_bad_action) and isinstance(v_bad_action.get("data"), dict) and v_bad_action["data"].get("valid") is False
        token_assertions["token_rejected_wrong_resource"] = C.ok(v_bad_res) and isinstance(v_bad_res.get("data"), dict) and v_bad_res["data"].get("valid") is False
    else:
        token_verify = {}
        token_assertions.update({"token_valid_for_bound_action_resource": False,
                                 "token_rejected_wrong_action": False,
                                 "token_rejected_wrong_resource": False})

    # ---------------- E-PERF: 30 合法 + 10 非法输入 ----------------
    perf = {"task": TASK, "check": "E-PERF 决策延迟与非法输入拒绝", **meta,
            "endpoint": "POST /policy/kernel/decide", "status": "not_measured"}
    valid_lat, valid_server_us, valid_fail = [], [], []
    valid_all_allow = True
    rl_valid = 0
    if active_allow:
        for i in range(30):
            r = C.post("/policy/kernel/decide", {
                "action": action, "resourceType": "LivePerfProbe", "resourceId": "perf-%d" % i,
                "correlationId": "live-%s-perf-%d" % (RUN_ID, i), "facts": DSL_GOOD_FACTS,
            }, ops_tok, pace=0.12)
            rl_valid += r.get("rateLimit429", 0)
            d = r.get("data") if isinstance(r.get("data"), dict) else {}
            if C.ok(r):
                valid_lat.append(float(r.get("ms") or 0.0))
                lu = d.get("latencyUs")
                if isinstance(lu, (int, float)) or (isinstance(lu, str) and lu.replace(".", "", 1).isdigit()):
                    valid_server_us.append(float(lu))
                if d.get("decision") != "ALLOW":
                    valid_all_allow = False
            else:
                valid_fail.append({"i": i, "http": r.get("http"), "code": r.get("code"),
                                   "msg": r.get("msg"), "attempts": r.get("attempts")})
    invalid_lat = []
    invalid_results = []
    rl_invalid = 0
    for i in range(10):
        r = C.post("/policy/kernel/decide", {
            "resourceType": "LivePerfProbe", "resourceId": "perf-bad-%d" % i,
            "correlationId": "live-%s-perf-bad-%d" % (RUN_ID, i),
            "facts": DSL_GOOD_FACTS,
        }, ops_tok, pace=0.12)
        rl_invalid += r.get("rateLimit429", 0)
        rejected_ok = C.rejected(r) and "POLICY_ACTION_REQUIRED" in str(r.get("msg"))
        invalid_results.append({"i": i, "http": r.get("http"), "code": r.get("code"),
                                "msg": r.get("msg"), "rejectedExpectedly": rejected_ok,
                                "ms": r.get("ms")})
        if rejected_ok:
            invalid_lat.append(float(r.get("ms") or 0.0))

    valid_stats = C.percentiles(valid_lat)
    invalid_stats = C.percentiles(invalid_lat)
    server_stats = C.percentiles(valid_server_us)
    perf.update({
        "validSamples": {"requested": 30, "success": len(valid_lat), "failureCount": len(valid_fail),
                         "allDecisionsAllow": valid_all_allow,
                         "clientLatencyMs": valid_stats,
                         "serverDecisionLatencyUs": server_stats},
        "invalidInputSamples": {"requested": 10, "rejectedExpectedly": len(invalid_lat),
                                "clientLatencyMs": invalid_stats, "results": invalid_results},
        "successCount": len(valid_lat), "failureCount": len(valid_fail), "failuresSample": valid_fail[:5],
        "expectedRejectionCount": len(invalid_lat),
        "rateLimit": {"source": "UserQuotaInterceptor 单用户令牌桶", "retry429": rl_valid + rl_invalid,
                      "pacing": "请求间隔 >=110ms；429 按 Retry-After:1 退避重试并计数"},
        "scope": "真实 HTTP POST /policy/kernel/decide：30 次合法采样 + 10 次非法输入拒绝 + 真实决策日志写入",
        "measurement": "对 8083 在线服务逐次真实调用，客户端耗时取自身计时，服务端耗时取响应 latencyUs",
        "note": "任务卡未给出明确 P95 数值阈值，本证据只报告真实测量分布；非法输入按预期拒绝，不计为系统错误",
    })
    perf_assertions = {
        "perf_30_valid_samples_success": len(valid_lat) == 30,
        "perf_valid_all_allow": bool(active_allow and valid_all_allow),
        "perf_zero_unexpected_errors": len(valid_fail) == 0,
        "perf_invalid_10_rejected": len(invalid_lat) == 10,
        "perf_latency_measured": valid_stats["count"] == 30 and valid_stats["p95"] is not None
                                and invalid_stats["p95"] is not None,
        "perf_server_latency_measured": server_stats["count"] > 0,
    }
    perf["assertions"] = perf_assertions
    perf["status"] = "passed" if all(perf_assertions.values()) else "failed"

    # ---------------- 决策日志 GET + psql 回读 ----------------
    dec_api = C.get("/policy/kernel/decisions?action=" + urllib.parse.quote(action), token=ops_tok)
    dec_rows_api = dec_api.get("data") if isinstance(dec_api.get("data"), list) else []
    our_api = [r for r in dec_rows_api if isinstance(r, dict)
               and str(r.get("correlationId") or "").startswith("live-%s-" % RUN_ID)]
    allow_rows = [r for r in our_api if r.get("decision") == "ALLOW"]
    deny_rows = [r for r in our_api if r.get("decision") == "DENY"]
    dec_sql = C.psql_json(
        "select coalesce(json_agg(t order by t.decision_id), '[]'::json) from ("
        "select decision_id, action, resource_type, resource_id, subject_id, decision, reason, "
        "policy_code, policy_version, correlation_id, latency_us, "
        "to_char(decided_at,'YYYY-MM-DD HH24:MI:SS') as decided_at "
        "from sys_policy_decision_log where action='" + action + "' "
        "order by decision_id desc limit 200) t")
    dec_db_rows = dec_sql.get("rows") if isinstance(dec_sql.get("rows"), list) else []
    our_db = [r for r in dec_db_rows if isinstance(r, dict)
              and str(r.get("correlation_id") or "").startswith("live-%s-" % RUN_ID)]
    db_good = [r for r in our_db if r.get("decision") == "ALLOW"
               and r.get("policy_code") == allow_code and r.get("policy_version") == "1.0.0"
               and isinstance(r.get("latency_us"), int)]
    trace_assertions = {
        "decisions_endpoint_200": C.ok(dec_api),
        "api_rows_contain_run_allow_and_deny": len(allow_rows) > 0 and len(deny_rows) > 0,
        "api_rows_have_policy_and_correlation": any(
            str(r.get("policy") or "").startswith(allow_code + "@") and r.get("correlationId")
            for r in allow_rows),
        "psql_readback_ok": dec_sql.get("ok") is True,
        "psql_rows_contain_run": len(our_db) >= 10,
        "psql_allow_row_has_policy_version_latency": len(db_good) > 0,
    }

    # ---------------- 冲突检测 ----------------
    conflict_steps = []
    conflict_assertions = {}
    deny_create = C.post("/policy/kernel/policies", {
        "code": deny_code, "version": "1.0.0", "priority": 100, "effect": "DENY",
        "dsl": {"actions": [action]},
    }, ops_tok)
    conflict_steps.append({"step": "createDraft_deny_same_priority", "response": C.slim(deny_create)})
    deny_active = False
    if C.ok(deny_create) and tok_a and tok_b:
        ds = C.post("/policy/kernel/policies/%s/1.0.0/submit" % deny_code, token=ops_tok)
        da1 = C.post("/policy/kernel/policies/%s/1.0.0/approve" % deny_code, token=tok_a)
        da2 = C.post("/policy/kernel/policies/%s/1.0.0/approve" % deny_code, token=tok_b)
        conflict_steps += [{"step": "submit_deny", "response": C.slim(ds)},
                           {"step": "approve_deny_A", "response": C.slim(da1)},
                           {"step": "approve_deny_B_activates", "response": C.slim(da2)}]
        deny_active = C.ok(da2) and isinstance(da2.get("data"), dict) and da2["data"].get("status") == "ACTIVE"
    cf = C.get("/policy/kernel/conflicts", token=ops_tok)
    cf_rows = cf.get("data") if isinstance(cf.get("data"), list) else []
    hit = [c for c in cf_rows if isinstance(c, dict)
           and c.get("type") == "EFFECT_CONFLICT" and action in (c.get("action") or [])]
    decide_deny = C.post("/policy/kernel/decide", {
        "action": action, "resourceType": "LiveConflictProbe", "resourceId": "r-deny",
        "correlationId": "live-%s-conflict" % RUN_ID, "facts": DSL_GOOD_FACTS,
    }, ops_tok)
    dd = decide_deny.get("data") if isinstance(decide_deny.get("data"), dict) else {}
    conflict_steps.append({"step": "decide_after_conflict_should_deny", "response": C.slim(decide_deny)})
    conflict_assertions = {
        "deny_policy_activated": deny_active,
        "conflicts_endpoint_200": C.ok(cf),
        "effect_conflict_detected": len(hit) > 0,
        "deny_overrides_conflict": C.ok(decide_deny) and dd.get("decision") == "DENY"
                                  and dd.get("policy") == "%s@1.0.0" % deny_code,
    }
    conflict_info = {"steps": conflict_steps, "matchedConflict": hit[:3], "assertions": conflict_assertions}

    # ---------------- 回滚 ----------------
    rb_steps = []
    rb_assertions = {"v2_activated": False, "rollback_returns_v1_active": False}
    v2_create = C.post("/policy/kernel/policies", {
        "code": allow_code, "version": "2.0.0", "priority": 90, "effect": "ALLOW",
        "dsl": {"actions": [action], "conditions": DSL_ALL_OPS},
    }, ops_tok)
    rb_steps.append({"step": "createDraft_v2", "response": C.slim(v2_create)})
    if C.ok(v2_create) and tok_a and tok_b:
        s2 = C.post("/policy/kernel/policies/%s/2.0.0/submit" % allow_code, token=ops_tok)
        a2_1 = C.post("/policy/kernel/policies/%s/2.0.0/approve" % allow_code, token=tok_a)
        a2_2 = C.post("/policy/kernel/policies/%s/2.0.0/approve" % allow_code, token=tok_b)
        rb_steps += [{"step": "submit_v2", "response": C.slim(s2)},
                     {"step": "approve_v2_A", "response": C.slim(a2_1)},
                     {"step": "approve_v2_B_activates", "response": C.slim(a2_2)}]
        rb_assertions["v2_activated"] = C.ok(a2_2) and isinstance(a2_2.get("data"), dict) \
            and a2_2["data"].get("status") == "ACTIVE"
        rb = C.post("/policy/kernel/policies/%s/1.0.0/rollback" % allow_code, token=ops_tok)
        rb_steps.append({"step": "rollback_to_v1", "response": C.slim(rb)})
        rbd = rb.get("data") if isinstance(rb.get("data"), dict) else {}
        rb_assertions["rollback_returns_v1_active"] = C.ok(rb) and rbd.get("status") == "ACTIVE" \
            and rbd.get("version") == "1.0.0"
    pol_sql = C.psql_json(
        "select coalesce(json_agg(t order by t.code, t.version), '[]'::json) from ("
        "select policy_id, code, version, priority, effect, status, created_by, approved_by_1, approved_by_2, "
        "to_char(activated_at,'YYYY-MM-DD HH24:MI:SS') as activated_at "
        "from sys_policy_definition where code in ('" + allow_code + "','" + deny_code + "') "
        "order by code, version) t")
    pol_rows = pol_sql.get("rows") if isinstance(pol_sql.get("rows"), list) else []
    status_map = {("%s@%s" % (r.get("code"), r.get("version"))): r.get("status")
                  for r in pol_rows if isinstance(r, dict)}
    rb_assertions["psql_readback_ok"] = pol_sql.get("ok") is True
    rb_assertions["psql_v1_active_after_rollback"] = status_map.get(allow_code + "@1.0.0") == "ACTIVE"
    rb_assertions["psql_v2_deprecated_after_rollback"] = status_map.get(allow_code + "@2.0.0") == "DEPRECATED"
    rb_assertions["psql_deny_active"] = status_map.get(deny_code + "@1.0.0") == "ACTIVE"
    rollback_info = {"steps": rb_steps, "psqlRows": pol_rows, "assertions": rb_assertions}

    # ---------------- E-SEC 红队 ----------------
    sec_attempts = []
    r = C.post("/policy/kernel/decide", {"action": action}, token=None)
    sec_attempts.append({"name": "decide_without_token", "rejected": C.rejected(r), "response": C.slim(r)})
    r = C.post("/policy/kernel/decide", {"action": action}, token="invalid-token-live")
    sec_attempts.append({"name": "decide_invalid_token", "rejected": C.rejected(r), "response": C.slim(r)})
    if tok_nr:
        r = C.post("/policy/kernel/decide", {"action": action}, token=tok_nr)
        sec_attempts.append({"name": "roleless_user_decide", "rejected": C.rejected(r), "response": C.slim(r)})
        r = C.get("/policy/kernel/conflicts", token=tok_nr)
        sec_attempts.append({"name": "roleless_user_conflicts", "rejected": C.rejected(r), "response": C.slim(r)})
    else:
        sec_attempts.append({"name": "roleless_user_decide", "rejected": False, "note": "no roleless token"})
        sec_attempts.append({"name": "roleless_user_conflicts", "rejected": False, "note": "no roleless token"})
    bad_draft_code = "live.bad.%s" % SUFFIX
    r = C.post("/policy/kernel/policies", {"code": bad_draft_code, "version": "v1", "effect": "ALLOW",
                                           "dsl": {"actions": [action]}}, ops_tok)
    sec_attempts.append({"name": "createDraft_invalid_version", "rejected": C.rejected(r), "response": C.slim(r)})
    r = C.post("/policy/kernel/policies", {"code": bad_draft_code, "version": "1.0.0", "effect": "MAYBE",
                                           "dsl": {"actions": [action]}}, ops_tok)
    sec_attempts.append({"name": "createDraft_invalid_effect", "rejected": C.rejected(r), "response": C.slim(r)})
    r = C.post("/policy/kernel/policies", {"code": bad_draft_code, "version": "1.0.0", "effect": "ALLOW",
                                           "dsl": {"actions": []}}, ops_tok)
    sec_attempts.append({"name": "createDraft_empty_actions", "rejected": C.rejected(r), "response": C.slim(r)})
    cross = C.post("/auth/login", {
        "clientId": C.CLIENT_ID, "grantType": "password", "tenantId": "999999",
        "username": C.ADMIN_USER, "password": C.ADMIN_PASS,
    }, token=None)
    sec_attempts.append({"name": "cross_tenant_login_admin", "rejected": C.rejected(cross),
                         "response": C.slim(cross)})
    sec_assertions = {"all_red_team_attempts_rejected": all(a["rejected"] for a in sec_attempts),
                      "attemptCount": len(sec_attempts)}

    # ---------------- surefire 真实输出 ----------------
    classes = [
        "org.flowengine.system.service.impl.PolicyKernelActionServiceTest",
        "org.flowengine.system.service.impl.ActionGatewayActionServiceTest",
        "org.flowengine.system.service.impl.PolicyKernelRuntimeGateTest",
    ]
    surefire = C.read_surefire(classes)
    unit_tests_total = sum(v.get("tests", 0) for v in surefire.values() if v.get("found"))
    unit_assertions = {
        "surefire_reports_found": all(v.get("found") for v in surefire.values()),
        "all_reports_green": all(v.get("found") and v.get("tests", 0) > 0 and v.get("failures") == 0
                                 and v.get("errors") == 0 and v.get("skipped") == 0
                                 for v in surefire.values()),
        "unit_case_count_positive": unit_tests_total > 0,
    }
    unit_info = {"task": TASK, "check": "UNIT 真实 surefire 输出（只读解析，不执行 mvn）", **meta,
                 "surefire": surefire, "totalCases": unit_tests_total,
                 "assertions": unit_assertions, "status": "passed" if all(unit_assertions.values()) else "failed"}

    # ---------------- 生成 e_*.json ----------------
    e_assertions = {
        "create_draft_ignores_injected_status_approvers": create_ok,
        "submit_pending_approval": submit_ok,
        "self_approval_rejected": self_rejected,
        "first_distinct_approver_recorded": first_ok,
        "same_approver_rejected": same_rejected,
        "second_distinct_approver_activates": active_allow,
        "db_readback_ok": pol_sql.get("ok") is True and dec_sql.get("ok") is True,
    }
    e_e2e = {
        "task": TASK, "check": "E-E2E Policy Kernel 生命周期/DSL/冲突/回滚/令牌/决策日志",
        **meta, "httpE2e": True, "dbE2e": bool(e_assertions["db_readback_ok"]), "browserE2e": False,
        "executionKind": "real HTTP against live Spring Boot 8083 + psql SELECT readback",
        "scope": "Policy DSL/version/dual approval/conflict/rollback/decision log/capability token on live service",
        "status": "passed" if all([
            all(e_assertions.values()), all(dsl_assertions.values()), all(token_assertions.values()),
            all(conflict_assertions.values()), all(rb_assertions.values()),
        ]) else "failed",
        "endpoints": ["POST /policy/kernel/policies", "POST /policy/kernel/policies/{code}/{version}/submit",
                      "POST /policy/kernel/policies/{code}/{version}/approve",
                      "POST /policy/kernel/policies/{code}/{version}/rollback",
                      "POST /policy/kernel/decide", "POST /policy/kernel/tokens/verify",
                      "GET /policy/kernel/conflicts", "GET /policy/kernel/decisions"],
        "lifecycle": lifecycle,
        "dslCases": dsl_cases,
        "dslAssertions": dsl_assertions,
        "tokenVerify": token_verify,
        "tokenAssertions": token_assertions,
        "conflict": conflict_info,
        "rollback": rollback_info,
        "assertions": e_assertions,
        "dbReadback": {"policies": pol_rows, "decisionLogSample": dec_db_rows[:5],
                       "decisionLogRunRows": len(our_db)},
    }
    e_contract = {
        "task": TASK, "check": "E-CONTRACT 策略 DSL/冲突/版本生命周期", **meta,
        "status": "passed" if all([all(dsl_assertions.values()), all(conflict_assertions.values()),
                                   all(rb_assertions.values()), all(e_assertions.values())]) else "failed",
        "dslOps": ["EQ", "NE", "IN", "NOT_IN", "EXISTS", "CONTAINS", "GTE", "LTE"],
        "dslAssertions": dsl_assertions, "dslCases": dsl_cases,
        "conflict": conflict_info, "rollback": rollback_info,
        "lifecycleAssertions": e_assertions,
        "psqlPolicyRows": pol_rows,
        "assertions": {**dsl_assertions, **conflict_assertions, **rb_assertions, **e_assertions},
    }
    e_perf = perf
    e_trace = {
        "task": TASK, "check": "E-TRACE 决策日志", **meta,
        "status": "passed" if all(trace_assertions.values()) else "failed",
        "endpoint": "GET /policy/kernel/decisions?action=" + action,
        "httpE2e": True, "dbE2e": bool(dec_sql.get("ok")),
        "executionKind": "real HTTP GET + psql SELECT readback",
        "apiResponse": C.slim(dec_api, max_chars=1200),
        "apiRunRows": our_api[:5], "apiRunRowCount": len(our_api),
        "psqlRows": dec_db_rows[:5], "psqlRunRowCount": len(our_db),
        "sampleGoodRow": db_good[0] if db_good else None,
        "assertions": trace_assertions,
    }
    e_sec = {
        "task": TASK, "check": "E-SEC 权限矩阵/红队", **meta,
        "status": "passed" if all(a["rejected"] for a in sec_attempts) else "failed",
        "attempts": sec_attempts, "probeUsers": {"approverA": user_a, "approverB": user_b, "roleless": user_nr},
        "assertions": {"all_red_team_attempts_rejected": all(a["rejected"] for a in sec_attempts)},
    }
    e_unit = unit_info
    e_unit["task"] = TASK

    files = [
        C.write_json(TASK, "e_contract.json", e_contract),
        C.write_json(TASK, "e_e2e.json", e_e2e),
        C.write_json(TASK, "e_perf.json", e_perf),
        C.write_json(TASK, "e_trace.json", e_trace),
        C.write_json(TASK, "e_sec.json", e_sec),
        C.write_json(TASK, "e_unit.json", e_unit),
    ]

    all_pass = (all(e_assertions.values()) and all(dsl_assertions.values())
                and all(token_assertions.values()) and all(conflict_assertions.values())
                and all(rb_assertions.values()) and all(perf_assertions.values())
                and all(trace_assertions.values()) and sec_assertions["all_red_team_attempts_rejected"]
                and all(unit_assertions.values()))

    C.log(TAG, "e2e=%s dsl=%s token=%s conflict=%s rollback=%s perf=%s trace=%s sec=%s unit=%s" % (
        all(e_assertions.values()), all(dsl_assertions.values()), all(token_assertions.values()),
        all(conflict_assertions.values()), all(rb_assertions.values()), all(perf_assertions.values()),
        all(trace_assertions.values()), sec_assertions["all_red_team_attempts_rejected"],
        all(unit_assertions.values())))
    C.log(TAG, "perf valid count=%d p50=%s p95=%s max=%s ; invalid rejected=%d/%d ; surefire cases=%d" % (
        valid_stats["count"], valid_stats["p50"], valid_stats["p95"], valid_stats["max"],
        len(invalid_lat), 10, unit_tests_total))

    if all_pass:
        C.update_summary(TASK, {
            "evidenceGrade": "E-A",
            "method": ("真实运行：对 8083 在线服务执行 Policy Kernel 真实 HTTP 生命周期/DSL/双人审批/"
                       "冲突/回滚/令牌/决策日志 + psql SELECT 回读 + 30 次合法 decide 与 10 次非法输入拒绝的"
                       "真实延迟测量（runId=%s，%s）；单测证据读取真实 surefire XML（%d 例全绿）。"
                       "脚本 scripts/ai-native/live_d10501_policy_kernel.py" % (RUN_ID, C.now(), unit_tests_total)),
            "overclaim": None,
            "verifiedAt": C.now(),
            "gradedAt": C.now()[:10],
            "gradedBy": "真实运行证据升级（2026-12-25）",
            "evidenceConfidence": "high",
            "evidenceSummary": {"e_contract": "passed", "e_e2e": "passed", "e_perf": "passed",
                                "e_trace": "passed", "e_sec": "passed", "e_unit": "passed"},
            "liveRun": {"verifiedAt": C.now(), "runId": RUN_ID, "endpoint": "/policy/kernel/decide",
                        "dims": {"E2E": "passed", "PERF": "passed", "CONTRACT": "passed",
                                 "TRACE": "passed", "SEC": "passed", "UNIT": "passed"}},
            "liveEvidence": {"verifiedAt": C.now(), "runId": RUN_ID, "base": C.BASE,
                             "script": "scripts/ai-native/live_d10501_policy_kernel.py",
                             "evidenceFiles": files,
                             "observed": {
                                 "action": action,
                                 "allowCode": allow_code, "denyCode": deny_code,
                                 "perfValid": valid_stats, "perfInvalid": invalid_stats,
                                 "serverLatencyUs": server_stats,
                                 "invalidRejected": len(invalid_lat),
                                 "decisionLogRowsRun": len(our_db),
                                 "surefireCases": unit_tests_total},
                             "assertions": {"allPassed": True},
                             "notCovered": []},
            "eAUpgrade": {"at": C.now(), "previousGrade": "E-B", "newGrade": "E-A",
                          "basis": "真实 HTTP + psql 回读 + surefire 读取，所有声明维度均落盘；overclaim 已解决"},
        })
        C.log(TAG, "summary upgraded to E-A")
        return 0
    C.log(TAG, "assertions failed; summary NOT upgraded (stays E-B)")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
