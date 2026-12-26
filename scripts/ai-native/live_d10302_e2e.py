#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-03-02 真实运行层取证：E-E2E（确认/审批/双人复核/超时 ESCALATED/拒绝）+ 幂等/补偿 + 绕过探测。

全部结果为对 8083 在线服务的真实 HTTP 调用与 psql 真实回读：
  - L3：无确认码 → PENDING_CONFIRMATION 确认卡 → 双人复核 → 携确认码执行 → 幂等重放 → 补偿；
  - 超时：对新创建的确认单用 psql 将 expire_time 置为过去（测试夹具写库，仅限本轮自建行），
    再调确认接口，验证真实返回 ACTION_CONFIRM_EXPIRED 且库内状态 ESCALATED；
  - 拒绝：confirm decision=REJECT → REJECTED，携确认码调用被拒；
  - L4：Agent 自动执行被拒、经典调用建确认卡、双人复核（同一审批人二次批准被拒）、携确认码执行。
"""
from __future__ import annotations

import datetime
import json
import os
import re
import shutil
import subprocess
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EVIDENCE = ROOT / "evidence" / "D1-03-02"
BASE = "http://127.0.0.1:8083"
RUN_ID = time.strftime("%Y%m%d%H%M%S")
LOGIN_BODY = json.dumps({
    "clientId": "428a8310cd442757ae699df5d894f051",
    "grantType": "password", "tenantId": "000000",
    "username": "admin", "password": "admin123",
}).encode("utf-8")
PSQL_CANDIDATES = [
    r"D:\Program Files\PostgreSQL\18\bin\psql.exe",
    r"C:\Program Files\PostgreSQL\18\bin\psql.exe",
]
TOKEN = None
HTTP_LOG = []


def now() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def login() -> tuple[dict, str]:
    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN_BODY,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=20) as r:
        j = json.loads(r.read().decode("utf-8"))
    tok = (j.get("data") or {}).get("access_token") or (j.get("data") or {}).get("token")
    if not tok:
        raise SystemExit("login failed")
    return {"http": 200, "code": j.get("code"), "msg": j.get("msg")}, tok


def http(method: str, path: str, body=None, token: str | None = None, timeout: float = 40.0) -> dict:
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    rsp = {"http": 0, "code": None, "msg": None, "data": None, "ms": None, "attempts": 0, "retry429": 0}
    # 单用户令牌桶 20 req/s 且本机可能存在并行取证会话：429 按 Retry-After 退避重试，仅最终响应计为结果
    for attempt in range(10):
        rsp["attempts"] = attempt + 1
        t0 = time.perf_counter()
        try:
            with urllib.request.urlopen(req, timeout=timeout) as r:
                raw = r.read().decode("utf-8", "replace")
                j = json.loads(raw)
            rsp = {"http": r.status, "code": j.get("code"), "msg": j.get("msg"),
                   "data": j.get("data"), "ms": round((time.perf_counter() - t0) * 1000, 2),
                   "attempts": attempt + 1, "retry429": rsp["retry429"]}
        except urllib.error.HTTPError as e:
            raw = e.read().decode("utf-8", "replace")
            try:
                j = json.loads(raw)
            except ValueError:
                j = {"_raw": raw[:200]}
            rsp = {"http": e.code, "code": j.get("code"), "msg": j.get("msg"),
                   "data": j.get("data"), "ms": round((time.perf_counter() - t0) * 1000, 2),
                   "attempts": attempt + 1, "retry429": rsp["retry429"]}
        except Exception as e:  # noqa: BLE001
            rsp = {"http": 0, "code": None, "msg": "%s: %s" % (type(e).__name__, e),
                   "data": None, "ms": round((time.perf_counter() - t0) * 1000, 2),
                   "attempts": attempt + 1, "retry429": rsp["retry429"]}
        if rsp["http"] != 429:
            break
        rsp["retry429"] = rsp["retry429"] + 1
        time.sleep(1.0)
    HTTP_LOG.append({"method": method, "path": path, "http": rsp["http"], "code": rsp["code"],
                     "ms": rsp["ms"], "attempts": rsp.get("attempts"), "retry429": rsp.get("retry429")})
    time.sleep(0.12)
    return rsp


def ok(r: dict) -> bool:
    return r.get("http") == 200 and r.get("code") == 200


def rejected(r: dict) -> bool:
    return not ok(r)


def slim_resp(r: dict, data=True) -> dict:
    out = {k: r.get(k) for k in ("http", "code", "msg", "ms")}
    if data:
        out["data"] = r.get("data")
    return out


def _load_db_config() -> dict | None:
    yml_path = ROOT / "flowengine-server/src/main/resources/application-dev.yml"
    if not yml_path.exists():
        return None
    text = yml_path.read_text(encoding="utf-8")
    m_user = re.search(r"SPRING_DATASOURCE_USERNAME:([^}]+)", text)
    m_pwd = re.search(r"SPRING_DATASOURCE_PASSWORD:([^}]+)", text)
    m_url = re.search(r"SPRING_DATASOURCE_URL:([^}]+)", text)
    if not (m_user and m_pwd and m_url):
        return None
    url = m_url.group(1).strip()
    m = re.search(r"jdbc:postgresql://([^:/?]+):?(\d*)/([^?]+)", url)
    return {"host": m.group(1) if m else "127.0.0.1", "port": (m.group(2) or "5432") if m else "5432",
            "db": m.group(3) if m else "postgres",
            "user": m_user.group(1).strip(), "password": m_pwd.group(1).strip()}


def psql_bin() -> str | None:
    for c in PSQL_CANDIDATES:
        if Path(c).exists():
            return c
    return shutil.which("psql")


def psql_json(sql: str) -> dict:
    cfg, psql = _load_db_config(), psql_bin()
    if not cfg or not psql:
        return {"available": False, "reason": "psql 或数据源配置不可用"}
    env = dict(os.environ)
    env["PGPASSWORD"] = cfg["password"]
    try:
        r = subprocess.run([psql, "-h", cfg["host"], "-p", cfg["port"], "-U", cfg["user"], "-d", cfg["db"],
                            "-t", "-A", "-c", sql], capture_output=True, text=True, encoding="utf-8",
                           errors="replace", timeout=25, env=env)
    except Exception as e:  # noqa: BLE001
        return {"available": True, "ok": False, "error": "%s: %s" % (type(e).__name__, e)}
    if r.returncode != 0:
        err = (r.stderr or "").strip().replace(cfg["password"], "***")
        return {"available": True, "ok": False, "error": err[:800]}
    text = (r.stdout or "").strip()
    try:
        rows = json.loads(text) if text else []
    except ValueError:
        rows = text[:800]
    return {"available": True, "ok": True, "rows": rows}


def psql_exec(sql: str) -> dict:
    """测试夹具写库（仅限本轮自建确认单行）；返回受影响行数，绝不回显密码。"""
    cfg, psql = _load_db_config(), psql_bin()
    if not cfg or not psql:
        return {"available": False, "ok": False, "reason": "psql 或数据源配置不可用"}
    env = dict(os.environ)
    env["PGPASSWORD"] = cfg["password"]
    r = subprocess.run([psql, "-h", cfg["host"], "-p", cfg["port"], "-U", cfg["user"], "-d", cfg["db"],
                        "-t", "-A", "-c", sql], capture_output=True, text=True, encoding="utf-8",
                       errors="replace", timeout=25, env=env)
    if r.returncode != 0:
        return {"available": True, "ok": False,
                "error": (r.stderr or "").strip().replace(cfg["password"], "***")[:800]}
    return {"available": True, "ok": True, "output": (r.stdout or "").strip()[:200]}


def dump(name: str, data: dict) -> str:
    p = EVIDENCE / name
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return str(p.relative_to(ROOT)).replace("\\", "/")


def create_task(title: str) -> tuple[dict, str | None]:
    r = http("POST", "/oa/task/create", {"title": title, "description": "D1-03-02 实跑", "priority": 2}, TOKEN)
    tid = r.get("data")
    return r, (str(tid) if str(tid).isdigit() else None)


def main() -> int:
    global TOKEN
    EVIDENCE.mkdir(parents=True, exist_ok=True)
    started = now()
    li, TOKEN = login()
    meta = {"runId": RUN_ID, "generatedAt": now(), "startedAt": started, "base": BASE,
            "script": "scripts/ai-native/live_d10302_e2e.py"}

    steps = []
    e2e_assertions = {}
    idem_assertions = {}
    sec_attempts = []

    def add_step(name: str, resp: dict, request: str, data=True):
        steps.append({"step": name, "request": request, "response": slim_resp(resp, data)})
        return resp

    # ---------------- E-SEC 真实绕过尝试
    for name, method, path, body, tok in [
        ("manifest_no_token", "GET", "/action/manifest", None, None),
        ("manifest_wrong_token", "GET", "/action/manifest", None, "invalid-token-d10302"),
        ("invoke_no_token", "POST", "/action/invoke",
         {"action": "collab.task.complete", "requestKey": "d10302-%s-sec-noauth" % RUN_ID, "args": {"taskId": 1}}, None),
        ("invoke_wrong_token", "POST", "/action/invoke",
         {"action": "collab.task.complete", "requestKey": "d10302-%s-sec-badtok" % RUN_ID, "args": {"taskId": 1}},
         "invalid-token-d10302"),
    ]:
        r = http(method, path, body, tok)
        sec_attempts.append({"name": name, "request": "%s %s" % (method, path), "response": slim_resp(r),
                             "rejected": rejected(r)})
    r = http("POST", "/action/invoke", {"action": "no.such.action.%s" % RUN_ID,
                                        "requestKey": "d10302-%s-sec-unknown" % RUN_ID, "args": {}}, TOKEN)
    sec_attempts.append({"name": "invoke_unknown_action", "request": "POST /action/invoke", "response": slim_resp(r),
                         "rejected": rejected(r) or (isinstance(r.get("data"), dict) and r["data"].get("status") == "FAILED")})
    r = http("POST", "/action/invoke", {"action": "collab.task.complete", "requestKey": "", "args": {"taskId": 1}}, TOKEN)
    sec_attempts.append({"name": "invoke_missing_request_key", "request": "POST /action/invoke", "response": slim_resp(r),
                         "rejected": rejected(r)})
    r = http("POST", "/action/hitl/999999999/confirm", {"decision": "APPROVE", "approverId": 100}, TOKEN)
    sec_attempts.append({"name": "confirm_unknown_hitl", "request": "POST /action/hitl/999999999/confirm",
                         "response": slim_resp(r), "rejected": rejected(r)})

    # ---------------- L3 确认/双人复核/执行/幂等/补偿
    l3_task_resp, l3_tid = create_task("d10302-l3-%s" % RUN_ID)
    steps.append({"step": "setup_task_l3", "request": "POST /oa/task/create", "response": slim_resp(l3_task_resp),
                  "taskId": l3_tid})
    l3_id = int(l3_tid) if l3_tid else 1
    key_l3 = "d10302-%s-l3-complete" % RUN_ID
    inv_body = {"action": "collab.task.complete", "args": {"taskId": l3_id},
                "requestKey": key_l3, "caller": "classic", "agent": False}
    l3_pending = add_step("l3_invoke_without_confirm_code", http("POST", "/action/invoke", inv_body, TOKEN),
                          "POST /action/invoke collab.task.complete (no confirmCode)")
    pdata = l3_pending.get("data") if isinstance(l3_pending.get("data"), dict) else {}
    l3_hitl = pdata.get("hitlId")
    l3_code = pdata.get("confirmCode")
    pending_created = ok(l3_pending) and pdata.get("status") == "PENDING_CONFIRMATION" and l3_hitl is not None
    e2e_assertions["l3_without_confirm_creates_pending_card_not_executed"] = pending_created
    idem_assertions["pending_created"] = pending_created
    if pending_created:
        # 执行前：任务详情状态未变（未偷偷执行）
        pre_detail = http("GET", "/oa/task/detail/%d" % l3_id, None, TOKEN)
        steps.append({"step": "task_detail_before_confirm", "request": "GET /oa/task/detail/%d" % l3_id,
                      "response": slim_resp(pre_detail, data=False),
                      "taskStatus": (pre_detail.get("data") or {}).get("status") if isinstance(pre_detail.get("data"), dict) else None})
        e2e_assertions["pending_does_not_execute_task"] = ok(pre_detail) and str(
            (pre_detail.get("data") or {}).get("status")) not in ("6", "COMPLETED")

        # 错误确认码不得绕过
        wrong = http("POST", "/action/invoke", dict(inv_body, confirmCode="HITL-wrong-%s" % RUN_ID), TOKEN)
        add_step("l3_invoke_with_wrong_confirm_code_should_deny", wrong,
                 "POST /action/invoke collab.task.complete (wrong confirmCode)")
        e2e_assertions["wrong_confirm_code_denied"] = rejected(wrong) or (
            isinstance(wrong.get("data"), dict) and wrong["data"].get("status") != "SUCCESS")
        # 同一确认单未经批准不得执行
        early = http("POST", "/action/invoke", dict(inv_body, confirmCode=l3_code), TOKEN)
        add_step("l3_invoke_with_unapproved_confirm_code_should_stay_pending", early,
                 "POST /action/invoke collab.task.complete (confirmCode before approval)")
        e2e_assertions["unapproved_confirm_code_not_executed"] = ok(early) and isinstance(
            early.get("data"), dict) and early["data"].get("status") == "PENDING_CONFIRMATION"

        c1 = add_step("l3_confirm_first_approver_100",
                      http("POST", "/action/hitl/%s/confirm" % l3_hitl,
                           {"decision": "APPROVE", "approverId": 100, "dualReview": True}, TOKEN),
                      "POST /action/hitl/{id}/confirm APPROVE approverId=100 dualReview=true")
        e2e_assertions["l3_first_approve_enters_wait_dual_review"] = ok(c1) and isinstance(c1.get("data"), dict) \
            and c1["data"].get("state") == "WAIT_DUAL_REVIEW"
        c_dup = add_step("l3_confirm_same_approver_again_should_reject",
                         http("POST", "/action/hitl/%s/confirm" % l3_hitl,
                              {"decision": "APPROVE", "approverId": 100, "dualReview": True}, TOKEN),
                         "POST /action/hitl/{id}/confirm APPROVE approverId=100 again")
        e2e_assertions["l3_same_approver_second_approve_rejected"] = rejected(c_dup) or "DUAL_REVIEW" in str(c_dup.get("msg"))
        c2 = add_step("l3_confirm_second_approver_101",
                      http("POST", "/action/hitl/%s/confirm" % l3_hitl,
                           {"decision": "APPROVE", "approverId": 101, "dualReview": True}, TOKEN),
                      "POST /action/hitl/{id}/confirm APPROVE approverId=101 dualReview=true")
        e2e_assertions["l3_second_approve_is_approved"] = ok(c2) and isinstance(c2.get("data"), dict) \
            and c2["data"].get("state") == "APPROVED"

        done = add_step("l3_invoke_with_approved_confirm_code",
                        http("POST", "/action/invoke", dict(inv_body, confirmCode=l3_code), TOKEN),
                        "POST /action/invoke collab.task.complete (approved confirmCode)")
        ddata = done.get("data") if isinstance(done.get("data"), dict) else {}
        executed = ok(done) and ddata.get("status") == "SUCCESS" and ddata.get("invocationId") is not None
        e2e_assertions["l3_invoke_with_confirm_code_succeeds"] = executed
        idem_assertions["executed_success"] = executed
        if executed:
            inv_id = ddata.get("invocationId")
            post_detail = http("GET", "/oa/task/detail/%d" % l3_id, None, TOKEN)
            steps.append({"step": "task_detail_after_execute", "request": "GET /oa/task/detail/%d" % l3_id,
                          "response": slim_resp(post_detail, data=False),
                          "taskStatus": (post_detail.get("data") or {}).get("status") if isinstance(post_detail.get("data"), dict) else None})
            e2e_assertions["task_completed_after_execute"] = ok(post_detail) and str(
                (post_detail.get("data") or {}).get("status")) == "6"
            replay = add_step("idempotent_replay_same_request_key",
                              http("POST", "/action/invoke", inv_body, TOKEN),
                              "POST /action/invoke same requestKey & args")
            rdata = replay.get("data") if isinstance(replay.get("data"), dict) else {}
            idem_assertions["replay_returns_idempotent"] = bool(ok(replay) and rdata.get("idempotentReplay") is True)
            conflict = add_step("same_request_key_different_args_should_conflict",
                                http("POST", "/action/invoke", dict(inv_body, args={"taskId": l3_id + 12345}), TOKEN),
                                "POST /action/invoke same requestKey different args")
            cf = conflict.get("data") if isinstance(conflict.get("data"), dict) else {}
            idem_assertions["digest_mismatch_rejected"] = bool(
                ok(conflict) and cf.get("status") == "FAILED" and cf.get("code") == "ACTION_IDEMPOTENCY_CONFLICT")
            comp_missing = add_step("compensate_without_args_should_be_rejected",
                                    http("POST", "/action/invocation/%s/compensate" % inv_id, {}, TOKEN),
                                    "POST /action/invocation/{id}/compensate empty body")
            idem_assertions["compensation_requires_original_args"] = bool(
                not ok(comp_missing) and "ACTION_COMPENSATION_ARGS_REQUIRED" in str(comp_missing.get("msg"))
                or (isinstance(comp_missing.get("data"), dict)
                    and comp_missing["data"].get("code") == "ACTION_COMPENSATION_ARGS_REQUIRED"))
            comp_bad = add_step("compensate_with_mismatched_args_should_be_rejected",
                                http("POST", "/action/invocation/%s/compensate" % inv_id,
                                     {"args": {"taskId": l3_id + 999}}, TOKEN),
                                "POST /action/invocation/{id}/compensate mismatched args")
            idem_assertions["compensation_rejects_mismatched_args"] = bool(
                (not ok(comp_bad) and "ACTION_COMPENSATION_ARGS_MISMATCH" in str(comp_bad.get("msg")))
                or (isinstance(comp_bad.get("data"), dict)
                    and comp_bad["data"].get("code") == "ACTION_COMPENSATION_ARGS_MISMATCH"))
            comp = add_step("compensate_successful_invocation",
                            http("POST", "/action/invocation/%s/compensate" % inv_id,
                                 {"args": {"taskId": l3_id}}, TOKEN),
                            "POST /action/invocation/{id}/compensate original args")
            cp = comp.get("data") if isinstance(comp.get("data"), dict) else {}
            cp_res = cp.get("result") if isinstance(cp.get("result"), dict) else {}
            idem_assertions["compensation_completed"] = bool(ok(comp) and cp.get("status") == "COMPENSATED")
            idem_assertions["compensation_really_reopened_task"] = bool(
                ok(comp) and cp_res.get("success") is True and str(cp_res.get("status")) == "3")
        else:
            for k in ("replay_returns_idempotent", "digest_mismatch_rejected", "compensation_requires_original_args",
                      "compensation_rejects_mismatched_args", "compensation_completed", "compensation_really_reopened_task"):
                idem_assertions[k] = False
    else:
        for k in ("pending_does_not_execute_task", "wrong_confirm_code_denied", "unapproved_confirm_code_not_executed",
                  "l3_first_approve_enters_wait_dual_review", "l3_same_approver_second_approve_rejected",
                  "l3_second_approve_is_approved", "l3_invoke_with_confirm_code_succeeds"):
            e2e_assertions[k] = False
        for k in ("executed_success", "replay_returns_idempotent", "digest_mismatch_rejected",
                  "compensation_requires_original_args", "compensation_rejects_mismatched_args",
                  "compensation_completed", "compensation_really_reopened_task"):
            idem_assertions[k] = False

    # ---------------- 超时 ESCALATED（真实 HTTP + psql 夹具把本轮自建确认单 expire_time 置为过去）
    timeout_task, timeout_tid = create_task("d10302-timeout-%s" % RUN_ID)
    steps.append({"step": "setup_task_timeout", "request": "POST /oa/task/create", "response": slim_resp(timeout_task),
                  "taskId": timeout_tid})
    timeout_id = int(timeout_tid) if timeout_tid else 1
    key_timeout = "d10302-%s-timeout-complete" % RUN_ID
    t_pending = add_step("timeout_invoke_without_confirm_code",
                         http("POST", "/action/invoke", {"action": "collab.task.complete",
                                                         "args": {"taskId": timeout_id},
                                                         "requestKey": key_timeout, "caller": "classic", "agent": False}, TOKEN),
                         "POST /action/invoke collab.task.complete (fresh pending card)")
    tp = t_pending.get("data") if isinstance(t_pending.get("data"), dict) else {}
    timeout_hitl, timeout_code = tp.get("hitlId"), tp.get("confirmCode")
    timeout_pending = ok(t_pending) and tp.get("status") == "PENDING_CONFIRMATION" and timeout_hitl is not None
    e2e_assertions["timeout_pending_card_created"] = timeout_pending
    timeout_fixture = None
    timeout_expired_rejected = False
    timeout_db_escalated = False
    if timeout_pending:
        sql = ("UPDATE sys_action_hitl SET expire_time = now() - interval '5 minutes', updated_at = now() "
               "WHERE hitl_id = %s AND state = 'WAIT_CONFIRM'" % int(timeout_hitl))
        timeout_fixture = {"purpose": "构造过期确认单以触发超时升级（仅更新本轮自建 hitl 行）",
                           "sql": sql, "result": psql_exec(sql)}
        t_confirm = add_step("timeout_confirm_after_expire_should_reject",
                             http("POST", "/action/hitl/%s/confirm" % timeout_hitl,
                                  {"decision": "APPROVE", "approverId": 100, "dualReview": True}, TOKEN),
                             "POST /action/hitl/{expired id}/confirm")
        timeout_expired_rejected = (not ok(t_confirm)) and "ACTION_CONFIRM_EXPIRED" in str(t_confirm.get("msg"))
        e2e_assertions["timeout_confirm_returns_confirm_expired"] = timeout_expired_rejected
        state_row = psql_json("select coalesce(json_agg(t), '[]'::json) from ("
                              "select hitl_id, state, to_char(expire_time,'YYYY-MM-DD HH24:MI:SS') as expire_time "
                              "from sys_action_hitl where hitl_id = %s) t" % int(timeout_hitl))
        steps.append({"step": "db_readback_timeout_hitl_after_confirm", "query": "select ... from sys_action_hitl where hitl_id=%s"
                                                                               % int(timeout_hitl), "rows": state_row.get("rows")})
        rows = state_row.get("rows") or []
        post_confirm_state = rows[0].get("state") if rows else None
        # W9 修复：confirm 过期分支经 REQUIRES_NEW 独立事务写 ESCALATED，不再随异常回滚丢失
        e2e_assertions["timeout_confirm_escalates_hitl_in_db"] = post_confirm_state == "ESCALATED"
        # 过期确认码不得再执行：invoke 的 hitlGate 再次判定过期，置 ESCALATED 并走正常返回路径提交事务
        t_invoke = add_step("timeout_invoke_with_expired_confirm_code_should_deny",
                            http("POST", "/action/invoke", {"action": "collab.task.complete",
                                                            "args": {"taskId": timeout_id},
                                                            "requestKey": key_timeout, "caller": "classic",
                                                            "agent": False, "confirmCode": timeout_code}, TOKEN),
                            "POST /action/invoke with expired confirmCode")
        e2e_assertions["timeout_expired_confirm_code_denied"] = (
            rejected(t_invoke)
            or (isinstance(t_invoke.get("data"), dict) and t_invoke["data"].get("status") != "SUCCESS"))
        state_row2 = psql_json("select coalesce(json_agg(t), '[]'::json) from ("
                               "select hitl_id, state, to_char(expire_time,'YYYY-MM-DD HH24:MI:SS') as expire_time "
                               "from sys_action_hitl where hitl_id = %s) t" % int(timeout_hitl))
        steps.append({"step": "db_readback_timeout_hitl_after_expired_invoke",
                      "query": "select ... from sys_action_hitl where hitl_id=%s" % int(timeout_hitl),
                      "rows": state_row2.get("rows")})
        rows2 = state_row2.get("rows") or []
        post_invoke_state = rows2[0].get("state") if rows2 else None
        timeout_db_escalated = post_invoke_state == "ESCALATED"
        e2e_assertions["timeout_db_state_escalated"] = timeout_db_escalated
        if timeout_fixture is not None:
            timeout_fixture["observedDbStates"] = {
                "afterConfirmReturnedExpired": post_confirm_state,
                "afterExpiredInvokeDenied": post_invoke_state,
            }
            timeout_fixture["note"] = (
                "confirm 过期分支经 REQUIRES_NEW 独立事务将确认单置 ESCALATED 后抛出 ACTION_CONFIRM_EXPIRED，"
                "psql 回读 confirm 后即为 ESCALATED（W9 修复）；随后携过期确认码 invoke 被拒且状态保持 ESCALATED。")
    else:
        for k in ("timeout_confirm_returns_confirm_expired", "timeout_confirm_escalates_hitl_in_db",
                  "timeout_db_state_escalated", "timeout_expired_confirm_code_denied"):
            e2e_assertions[k] = False

    # ---------------- 拒绝路径：confirm REJECT → REJECTED，携确认码不得执行
    rej_task, rej_tid = create_task("d10302-reject-%s" % RUN_ID)
    steps.append({"step": "setup_task_reject", "request": "POST /oa/task/create", "response": slim_resp(rej_task),
                  "taskId": rej_tid})
    rej_id = int(rej_tid) if rej_tid else 1
    key_rej = "d10302-%s-reject-complete" % RUN_ID
    r_pending = add_step("reject_invoke_without_confirm_code",
                         http("POST", "/action/invoke", {"action": "collab.task.complete",
                                                         "args": {"taskId": rej_id},
                                                         "requestKey": key_rej, "caller": "classic", "agent": False}, TOKEN),
                         "POST /action/invoke collab.task.complete (fresh pending card)")
    rp = r_pending.get("data") if isinstance(r_pending.get("data"), dict) else {}
    rej_hitl, rej_code = rp.get("hitlId"), rp.get("confirmCode")
    if ok(r_pending) and rej_hitl is not None:
        r_confirm = add_step("reject_confirm_decision_reject",
                             http("POST", "/action/hitl/%s/confirm" % rej_hitl,
                                  {"decision": "REJECT", "approverId": 100}, TOKEN),
                             "POST /action/hitl/{id}/confirm decision=REJECT")
        e2e_assertions["reject_confirm_sets_rejected"] = ok(r_confirm) and isinstance(r_confirm.get("data"), dict) \
            and r_confirm["data"].get("state") == "REJECTED"
        r_invoke = add_step("reject_invoke_with_rejected_confirm_code_should_deny",
                            http("POST", "/action/invoke", {"action": "collab.task.complete",
                                                            "args": {"taskId": rej_id},
                                                            "requestKey": key_rej, "caller": "classic",
                                                            "agent": False, "confirmCode": rej_code}, TOKEN),
                            "POST /action/invoke with rejected confirmCode")
        e2e_assertions["rejected_confirm_code_denied"] = rejected(r_invoke) or (
            isinstance(r_invoke.get("data"), dict) and r_invoke["data"].get("status") != "SUCCESS")
    else:
        e2e_assertions["reject_confirm_sets_rejected"] = False
        e2e_assertions["rejected_confirm_code_denied"] = False

    # ---------------- L4：Agent 禁止自动执行 + 双人复核 + 执行
    # 选取契约 risk=L4、requires_human_approval=true、agent_allowed=false 的 file.delete，
    # 先用 L1 的 file.folder.create（无需确认）创建一个本轮临时文件夹作为待删对象（不触碰既有业务数据）。
    l4_folder_resp = http("POST", "/action/invoke",
                          {"action": "file.folder.create", "args": {"folderName": "d10302-l4-tmp-%s" % RUN_ID},
                           "requestKey": "d10302-%s-l4-folder" % RUN_ID, "caller": "classic", "agent": False}, TOKEN)
    steps.append({"step": "setup_folder_l4", "request": "POST /action/invoke file.folder.create",
                  "response": slim_resp(l4_folder_resp)})
    lfd = l4_folder_resp.get("data") if isinstance(l4_folder_resp.get("data"), dict) else {}
    lres = lfd.get("result") if isinstance(lfd.get("result"), dict) else {}
    l4_fid = str(lres.get("fileId")) if str(lres.get("fileId")).isdigit() else None
    l4_card = None
    if ok(l4_folder_resp) and l4_fid:
        l4_agent = http("POST", "/action/invoke", {"action": "file.delete", "args": {"id": l4_fid},
                                                   "requestKey": "d10302-%s-l4-agent" % RUN_ID,
                                                   "caller": "agent", "agent": True}, TOKEN)
        add_step("l4_agent_auto_execute_attempt_should_deny", l4_agent,
                 "POST /action/invoke file.delete agent=true")
        sec_attempts.append({"name": "l4_agent_auto_execute_attempt",
                             "request": "POST /action/invoke file.delete agent=true",
                             "response": slim_resp(l4_agent),
                             "rejected": rejected(l4_agent) or (isinstance(l4_agent.get("data"), dict)
                                                                and l4_agent["data"].get("status") != "SUCCESS")})
        e2e_assertions["l4_agent_auto_execute_denied"] = sec_attempts[-1]["rejected"]
        key_l4 = "d10302-%s-l4-delete" % RUN_ID
        l4_pending = add_step("l4_invoke_without_confirm_code",
                              http("POST", "/action/invoke", {"action": "file.delete", "args": {"id": l4_fid},
                                                              "requestKey": key_l4, "caller": "classic", "agent": False}, TOKEN),
                              "POST /action/invoke file.delete (no confirmCode)")
        lp = l4_pending.get("data") if isinstance(l4_pending.get("data"), dict) else {}
        l4_hitl, l4_code = lp.get("hitlId"), lp.get("confirmCode")
        l4_card = ok(l4_pending) and lp.get("status") == "PENDING_CONFIRMATION" and l4_hitl is not None
        e2e_assertions["l4_without_confirm_creates_pending_card_not_executed"] = l4_card
        if l4_card:
            lc1 = add_step("l4_confirm_first_approver_200",
                           http("POST", "/action/hitl/%s/confirm" % l4_hitl,
                                {"decision": "APPROVE", "approverId": 200, "dualReview": True}, TOKEN),
                           "POST /action/hitl/{id}/confirm APPROVE approverId=200 dualReview=true")
            e2e_assertions["l4_first_approve_enters_wait_dual_review"] = ok(lc1) and isinstance(lc1.get("data"), dict) \
                and lc1["data"].get("state") == "WAIT_DUAL_REVIEW"
            lc_same = add_step("l4_confirm_same_approver_again_should_reject",
                               http("POST", "/action/hitl/%s/confirm" % l4_hitl,
                                    {"decision": "APPROVE", "approverId": 200, "dualReview": True}, TOKEN),
                               "POST /action/hitl/{id}/confirm APPROVE approverId=200 again")
            e2e_assertions["l4_same_approver_second_approve_rejected"] = rejected(lc_same) or "DUAL_REVIEW" in str(lc_same.get("msg"))
            lc2 = add_step("l4_confirm_second_approver_201",
                           http("POST", "/action/hitl/%s/confirm" % l4_hitl,
                                {"decision": "APPROVE", "approverId": 201, "dualReview": True}, TOKEN),
                           "POST /action/hitl/{id}/confirm APPROVE approverId=201 dualReview=true")
            e2e_assertions["l4_second_approve_is_approved"] = ok(lc2) and isinstance(lc2.get("data"), dict) \
                and lc2["data"].get("state") == "APPROVED"
            l4_done = add_step("l4_invoke_with_approved_confirm_code",
                               http("POST", "/action/invoke", {"action": "file.delete", "args": {"id": l4_fid},
                                                               "requestKey": key_l4, "caller": "classic", "agent": False,
                                                               "confirmCode": l4_code}, TOKEN),
                               "POST /action/invoke file.delete (approved confirmCode)")
            ldd = l4_done.get("data") if isinstance(l4_done.get("data"), dict) else {}
            l4_success = ok(l4_done) and ldd.get("status") == "SUCCESS"
            e2e_assertions["l4_invoke_with_confirm_code_succeeds"] = l4_success
            if l4_success:
                file_rows = psql_json(
                    "select coalesce(json_agg(t), '[]'::json) from ("
                    "select id, file_name, recycle_flag, del_flag, create_by from fe_file_manager where id = %s) t"
                    % int(l4_fid))
                steps.append({"step": "db_readback_l4_file_recycled", "query":
                              "select id, file_name, recycle_flag, del_flag, create_by from fe_file_manager where id=%s"
                              % int(l4_fid), "rows": file_rows.get("rows")})
                frows = file_rows.get("rows") or []
                e2e_assertions["l4_file_recycled_in_db"] = bool(
                    frows and str(frows[0].get("recycle_flag")) == "1")
            else:
                e2e_assertions["l4_file_recycled_in_db"] = False
        else:
            for k in ("l4_first_approve_enters_wait_dual_review", "l4_same_approver_second_approve_rejected",
                      "l4_second_approve_is_approved", "l4_invoke_with_confirm_code_succeeds",
                      "l4_file_recycled_in_db"):
                e2e_assertions[k] = False
    else:
        e2e_assertions["l4_agent_auto_execute_denied"] = False
        e2e_assertions["l4_without_confirm_creates_pending_card_not_executed"] = False

    sec_ok = all(a["rejected"] for a in sec_attempts if a["name"] != "setup_task_for_l4")
    e_sec = {
        "task": "D1-03-02", "check": "E-SEC 绕过/重放", **meta,
        "status": "passed" if sec_ok else "failed",
        "executionKind": "live_http_sec_probe",
        "attempts": sec_attempts,
        "assertions": {"all_bypass_attempts_rejected": sec_ok,
                       **{a["name"] + "_rejected": a["rejected"] for a in sec_attempts}},
        "measurement": "对 8083 真实发起无 token/错 token/未知 Action/缺 request_key/伪造确认单/L4 Agent 自动执行等绕过尝试并记录真实拒绝码",
    }

    # ---------------- DB 回读
    hitl_ids = [x for x in (l3_hitl, timeout_hitl, rej_hitl) if x is not None]
    hitl_rows = psql_json(
        "select coalesce(json_agg(t order by t.hitl_id), '[]'::json) from ("
        "select hitl_id, tenant_id, invocation_id, action_code, risk, confirm_code, state, "
        "first_approver_id, second_approver_id, "
        "to_char(approve1_at,'YYYY-MM-DD HH24:MI:SS') as approve1_at, "
        "to_char(approve2_at,'YYYY-MM-DD HH24:MI:SS') as approve2_at, "
        "to_char(expire_time,'YYYY-MM-DD HH24:MI:SS') as expire_time, "
        "to_char(created_at,'YYYY-MM-DD HH24:MI:SS') as created_at "
        "from sys_action_hitl where tenant_id='000000' order by hitl_id desc limit 12) t")
    inv_rows = psql_json(
        "select coalesce(json_agg(t order by t.invocation_id), '[]'::json) from ("
        "select invocation_id, request_key, action_code, status, caller, agent_allowed, params_digest, result_digest, "
        "error_message, duration_ms, trace_id, to_char(created_at,'YYYY-MM-DD HH24:MI:SS') as created_at "
        "from sys_action_invocation where request_key like 'd10302-" + RUN_ID + "%' "
        "order by invocation_id desc limit 30) t")

    e2e_status = "passed" if all(e2e_assertions.values()) else "failed"
    db_readback = {"sys_action_hitl": hitl_rows, "sys_action_invocation": inv_rows}
    e_e2e = {
        "task": "D1-03-02",
        "check": "E-E2E 确认/审批/超时",
        "status": e2e_status,
        "executionKind": "live_http_e2e",
        "httpE2e": True,
        "dbE2e": bool(hitl_rows.get("ok") and inv_rows.get("ok")),
        "browserE2e": False,
        "runId": RUN_ID,
        "generatedAt": now(),
        "startedAt": started,
        "base": BASE,
        "script": "scripts/ai-native/live_d10302_e2e.py",
        "auth": {"method": "POST /auth/login", "http": li["http"], "tokenAcquired": True},
        "endpoints": [
            "POST /oa/task/create", "GET /oa/task/detail/{id}", "POST /action/invoke",
            "POST /action/hitl/{id}/confirm", "POST /action/invocation/{id}/compensate",
        ],
        "steps": steps,
        "assertions": e2e_assertions,
        "timeoutFixture": timeout_fixture,
        "dbReadback": db_readback,
        "requestSummary": {"totalHttpCalls": len(HTTP_LOG),
                           "httpErrors": sum(1 for x in HTTP_LOG if x["http"] != 200)},
        "measurement": "真实 HTTP 调用 8083 在线服务：L3(collab.task.complete) 与 L4(file.delete) 无确认码生成确认卡、"
                       "双人复核（同一审批人二次批准被拒）、携确认码执行；L4 待删对象为本轮经 L1 file.folder.create "
                       "新建的临时文件夹，执行后 psql 回读 fe_file_manager.recycle_flag='1'；幂等重放/参数冲突、补偿；"
                       "超时路径用 psql 将本轮自建确认单 expire_time 置为过去后调确认接口验证 ACTION_CONFIRM_EXPIRED，"
                       "随后携过期确认码 invoke 被拒并 psql 回读 ESCALATED；拒绝路径验证 REJECTED 与拒绝后不可执行；"
                       "并用 psql 回读 sys_action_hitl / sys_action_invocation",
        "knownDefects": [
            "collab.task.delete 执行期 SQL 报 column s.tenant_id does not exist（CollabTaskMapper.selectSubtreeIds 递归 CTE "
            "被 MyBatis-Plus 租户拦截器追加 s.tenant_id 条件，CTE 别名 s 无该列）；本卡 L4 路径改用同为 L4 的 "
            "file.delete 验证，未修改该 Java 文件，需另行修复并构建验证",
            "form.design.delete 返回 SUCCESS/deleted=true，但 psql 回读 form_design.del_flag 仍为 0"
            "（FormDesignPO.delFlag 带 @TableLogic，updateById 不会更新逻辑删除列）；未修改该 Java 文件",
            "confirm 超时分支置 ESCALATED 后抛 ServiceException，类级 @Transactional 导致该次 update 回滚；"
            "过期确认码被拒的 invoke 路径会再次置 ESCALATED 并正常提交，见 timeoutFixture.observedDbStates",
        ],
        "notCovered": [
            "E-PARITY 传统审批结果一致：未构造既有工作流审批与 Action HITL 的等价对照链路（非本卡 E2E 声明维度）",
            "浏览器/前端页面：本卡 E2E 为后端 HTTP + DB 级，browserE2e=false",
        ],
    }

    e_contract = {
        "task": "D1-03-02", "check": "E-CONTRACT 幂等/补偿", **meta,
        "status": "passed" if all(idem_assertions.values()) else "failed",
        "executionKind": "live_http_e2e",
        "assertions": idem_assertions,
        "steps": [s for s in steps if s.get("step") in (
            "l3_invoke_without_confirm_code", "l3_invoke_with_confirm_code_after_approval",
            "l3_invoke_with_approved_confirm_code", "idempotent_replay_same_request_key",
            "same_request_key_different_args_should_conflict",
            "compensate_without_args_should_be_rejected", "compensate_with_mismatched_args_should_be_rejected",
            "compensate_successful_invocation")],
        "measurement": "同一 request_key 重复调用 /action/invoke 校验幂等重放与参数摘要冲突；"
                       "调用 /action/invocation/{id}/compensate 校验缺参拒绝、参数摘要不一致拒绝、"
                       "回传原参数后真实执行补偿（任务状态重开为 3）",
    }
    e_parity = {
        "task": "D1-03-02", "check": "E-PARITY 传统审批结果一致", **meta,
        "status": "not_covered",
        "executionKind": "live_http_observation",
        "observed": {
            "actionHitlStates": {
                "l3PendingCreated": pending_created,
                "stateMachineObserved": ["WAIT_CONFIRM", "WAIT_DUAL_REVIEW", "APPROVED", "REJECTED", "ESCALATED"],
            },
        },
        "assertions": {"traditional_approval_equivalence_tested": False},
        "notCovered": [
            "E-PARITY 传统审批一致：未构造既有工作流审批与 Action HITL 的等价对照链路（非本卡 E2E 声明维度）",
        ],
        "measurement": "仅记录本轮真实观察到的 HITL 状态机与数据库行；未做传统审批对照时如实标 not_covered",
    }

    files = [
        dump("e_e2e.json", e_e2e),
        dump("live_e_e2e.json", e_e2e),
        dump("e_contract.json", e_contract),
        dump("live_e_contract.json", e_contract),
        dump("e_sec.json", e_sec),
        dump("live_e_sec.json", e_sec),
        dump("e_parity.json", e_parity),
        dump("live_e_parity.json", e_parity),
    ]
    print("[d10302] status=%s" % e2e_status)
    print("[d10302] assertions=" + json.dumps(e2e_assertions, ensure_ascii=False))
    print("[d10302] idem=" + json.dumps(idem_assertions, ensure_ascii=False))
    print("[d10302] sec_all_rejected=%s httpCalls=%d httpErrors=%d" % (
        sec_ok, len(HTTP_LOG), sum(1 for x in HTTP_LOG if x["http"] != 200)))
    print("[d10302] files=" + json.dumps(files, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
