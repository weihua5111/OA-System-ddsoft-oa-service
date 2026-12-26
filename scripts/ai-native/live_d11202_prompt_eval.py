#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-12-02 真实运行层取证：Prompt/Skill 注册、真实评测门禁、灰度发布与回滚（E2E + E-EVAL）。

流程（全部真实 HTTP + psql 回读）：
  1) 注册 PROMPT 评测套件（v1.0.0）并运行：用例经模型网关真实调用上游模型并断言输出；
  2) 负向：旧入口自报 score 被拒、未评测通过 approve 被拒、提交不存在的 evalRunId 被拒；
  3) 注册 PROMPT v1.0.0 → submitEval(真实 evalRunId) → approve(GRAY 10%) → gray 100%(ACTIVE) → resolve；
  4) 注册 PROMPT v1.1.0（独立评测套件真实评测）→ submitEval → approve(GRAY 10%) → 按 bucket 分流验证
     （bucket<10 取 GRAY v1.1.0，bucket>=10 取 ACTIVE v1.0.0）→ gray 100% 使 v1.0.0 DEPRECATED；
  5) rollback 回 v1.0.0：计时并断言 ≤ 300s 预算，版本状态与 resolve 复核；
  6) SKILL 注册 + 评测（用例走 Action 网关 dry-run 真实执行）→ submitEval → approve → gray 100% → resolve；
  7) psql 回读 sys_prompt_skill / sys_eval_run / sys_ops_action_event（resolve 追踪）。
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
EVIDENCE = ROOT / "evidence" / "D1-12-02"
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
HTTP_LOG: list[dict] = []


def now() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def http(method: str, path: str, body=None, token: str | None = None, timeout: float = 120.0) -> dict:
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    rsp = {"http": 0, "code": None, "msg": None, "data": None, "ms": 0.0, "attempts": 0, "retry429": 0}
    for attempt in range(11):
        req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
        t0 = time.perf_counter()
        try:
            with urllib.request.urlopen(req, timeout=timeout) as r:
                j = json.loads(r.read().decode("utf-8", "replace"))
            rsp = {"http": r.status, "code": j.get("code"), "msg": j.get("msg"), "data": j.get("data"),
                   "ms": round((time.perf_counter() - t0) * 1000, 2), "attempts": attempt + 1,
                   "retry429": rsp["retry429"]}
        except urllib.error.HTTPError as e:
            raw = e.read().decode("utf-8", "replace")
            try:
                j = json.loads(raw)
            except ValueError:
                j = {"_raw": raw[:200]}
            rsp = {"http": e.code, "code": j.get("code"), "msg": j.get("msg"), "data": j.get("data"),
                   "ms": round((time.perf_counter() - t0) * 1000, 2), "attempts": attempt + 1,
                   "retry429": rsp["retry429"]}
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
    time.sleep(0.1)
    return rsp


def ok(r: dict) -> bool:
    return r.get("http") == 200 and r.get("code") == 200


def rejected(r: dict) -> bool:
    return not ok(r)


def has_msg(r: dict, needle: str) -> bool:
    return needle in str(r.get("msg") or "") or needle in json.dumps(r.get("data"), ensure_ascii=False)


def slim(r: dict) -> dict:
    return {k: r.get(k) for k in ("http", "code", "msg", "ms", "data")}


def login() -> tuple[dict, str | None]:
    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN_BODY,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=20) as r:
        j = json.loads(r.read().decode("utf-8"))
    tok = (j.get("data") or {}).get("access_token") or (j.get("data") or {}).get("token")
    return j, tok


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


def dump(name: str, data: dict) -> str:
    p = EVIDENCE / name
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return str(p.relative_to(ROOT)).replace("\\", "/")


def java_hash(s: str) -> int:
    h = 0
    for ch in s:
        h = (31 * h + ord(ch)) & 0xFFFFFFFF
    if h >= 0x80000000:
        h -= 0x100000000
    return h


def bucket_of(key: str) -> int:
    return java_hash(key) % 100


def find_keys() -> tuple[str, str, int, int]:
    low = high = None
    for i in range(2000):
        k = "d11202-bucket-%d" % i
        b = bucket_of(k)
        if low is None and b < 10:
            low, low_b = k, b
        if high is None and b >= 10:
            high, high_b = k, b
        if low and high:
            break
    return low, high, low_b, high_b


def main() -> int:
    global TOKEN
    EVIDENCE.mkdir(parents=True, exist_ok=True)
    started = now()
    li, TOKEN = login()
    meta = {"runId": RUN_ID, "generatedAt": now(), "startedAt": started, "base": BASE,
            "script": "scripts/ai-native/live_d11202_prompt_eval.py"}
    steps: list[dict] = []
    e2e_assertions: dict[str, bool] = {}
    eval_assertions: dict[str, bool] = {}

    def step(name: str, resp: dict, request: str, keep_data: bool = True) -> dict:
        steps.append({"step": name, "request": request,
                      "response": slim(resp) if keep_data else {k: resp.get(k) for k in ("http", "code", "msg", "ms")}})
        return resp

    prompt_code = "d11202-prompt-%s" % RUN_ID
    skill_code = "d11202-skill-%s" % RUN_ID
    suite_p1 = "d11202-suite-p1-%s" % RUN_ID
    suite_p2 = "d11202-suite-p2-%s" % RUN_ID
    suite_sk = "d11202-suite-sk-%s" % RUN_ID
    prompt_cases = [
        {"id": "c1", "input": "请只回答数字：1+1 等于几？", "prompt": "请只回答数字：1+1 等于几？",
         "expected": "2", "match": "contains"},
        {"id": "c2", "input": "请只回答一个中文词：中国的首都是哪里？", "prompt": "请只回答一个中文词：中国的首都是哪里？",
         "expected": "北京", "match": "contains"},
    ]

    # 临时任务（供 SKILL 评测用例 dry-run 参数校验使用）
    tr = http("POST", "/oa/task/create", {"title": "d11202-eval-tmp-%s" % RUN_ID,
                                          "description": "D1-12-02 评测参数校验临时任务", "priority": 2}, TOKEN)
    step("setup_task_for_skill_eval", tr, "POST /oa/task/create")
    tmp_task_id = str(tr.get("data")) if str(tr.get("data")).isdigit() else "1"

    # ---------------- 1) PROMPT v1.0.0：注册套件 + 真实评测运行
    reg_s1 = http("POST", "/evalops/suites", {
        "code": suite_p1, "name": "D1-12-02 PROMPT v1.0.0 评测套件", "targetType": "PROMPT",
        "targetVersion": "1.0.0", "threshold": 1.0, "cases": prompt_cases}, TOKEN)
    step("register_prompt_v1_eval_suite", reg_s1, "POST /evalops/suites")
    run_p1 = http("POST", "/evalops/suites/%s/run" % suite_p1, None, TOKEN)
    step("run_prompt_v1_eval_suite_real_model", run_p1, "POST /evalops/suites/{code}/run")
    rp1 = run_p1.get("data") if isinstance(run_p1.get("data"), dict) else {}
    rp1_id = rp1.get("runId")
    rp1_report = rp1.get("report") if isinstance(rp1.get("report"), dict) else {}
    prompt_v1_eval_ok = (ok(reg_s1) and ok(run_p1) and rp1.get("status") == "PASSED"
                         and rp1.get("gatePassed") is True and float(str(rp1.get("score") or 0)) >= 1.0
                         and str(rp1_report.get("executed")) == "2" and rp1_report.get("executionMode") == "kernel_model_gateway_executor")
    e2e_assertions["prompt_v1_real_eval_passed"] = prompt_v1_eval_ok
    eval_assertions["prompt_v1_run_passed_via_model_gateway"] = prompt_v1_eval_ok

    # ---------------- 2) 负向校验
    reg_p1 = http("POST", "/prompt-skills", {
        "code": prompt_code, "version": "1.0.0", "kind": "PROMPT", "name": "D1-12-02 Prompt v1",
        "content": "你是 OA 助手 v1，请简洁回答。", "evalSuite": suite_p1}, TOKEN)
    step("register_prompt_v1_draft", reg_p1, "POST /prompt-skills")
    regp1 = reg_p1.get("data") if isinstance(reg_p1.get("data"), dict) else {}
    e2e_assertions["prompt_v1_registered_draft"] = bool(ok(reg_p1) and regp1.get("status") == "DRAFT"
                                                       and regp1.get("evalStatus") == "PENDING")

    neg_score = http("POST", "/prompt-skills/%s/1.0.0/eval" % prompt_code, {"score": 1.0}, TOKEN)
    step("negative_submit_score_only_rejected", neg_score, "POST /prompt-skills/{code}/{version}/eval {score}")
    e2e_assertions["submit_score_only_rejected"] = rejected(neg_score) and has_msg(neg_score, "PS_EVAL_REQUIRED")

    neg_approve = http("POST", "/prompt-skills/%s/1.0.0/approve" % prompt_code, None, TOKEN)
    step("negative_approve_before_eval_rejected", neg_approve, "POST /prompt-skills/{code}/{version}/approve")
    e2e_assertions["approve_before_eval_rejected"] = rejected(neg_approve) and has_msg(neg_approve, "PS_EVAL_NOT_PASSED")

    neg_run = http("POST", "/prompt-skills/%s/1.0.0/eval" % prompt_code, {"evalRunId": 999999999}, TOKEN)
    step("negative_submit_unknown_eval_run_rejected", neg_run, "POST /prompt-skills/{code}/{version}/eval unknown runId")
    e2e_assertions["submit_unknown_eval_run_rejected"] = rejected(neg_run) and has_msg(neg_run, "PS_EVAL_RUN_NOT_FOUND")

    # ---------------- 3) submitEval(真实 run) → approve(GRAY 10%) → 100% ACTIVE → resolve
    sub_p1 = http("POST", "/prompt-skills/%s/1.0.0/eval" % prompt_code, {"evalRunId": rp1_id}, TOKEN)
    step("submit_prompt_v1_eval_with_real_run", sub_p1, "POST /prompt-skills/{code}/1.0.0/eval {evalRunId}")
    sp1 = sub_p1.get("data") if isinstance(sub_p1.get("data"), dict) else {}
    sub_p1_ok = bool(ok(sub_p1) and sp1.get("evalStatus") == "PASSED" and sp1.get("status") == "REVIEWED"
                     and sp1.get("passed") is True and float(str(sp1.get("evalScore") or 0)) >= 1.0)
    e2e_assertions["prompt_v1_submit_eval_backfills_passed_from_run"] = sub_p1_ok

    app_p1 = http("POST", "/prompt-skills/%s/1.0.0/approve" % prompt_code, None, TOKEN)
    step("approve_prompt_v1_gray_10", app_p1, "POST /prompt-skills/{code}/1.0.0/approve")
    ap1 = app_p1.get("data") if isinstance(app_p1.get("data"), dict) else {}
    e2e_assertions["prompt_v1_approve_enters_gray_10"] = bool(
        ok(app_p1) and ap1.get("status") == "GRAY" and str(ap1.get("trafficPercent")) == "10"
        and ap1.get("approvedBy") is not None)

    gray_p1 = http("POST", "/prompt-skills/%s/1.0.0/gray" % prompt_code, {"percent": 100}, TOKEN)
    step("gray_prompt_v1_to_100_active", gray_p1, "POST /prompt-skills/{code}/1.0.0/gray {percent:100}")
    gp1 = gray_p1.get("data") if isinstance(gray_p1.get("data"), dict) else {}
    e2e_assertions["prompt_v1_gray_to_100_active"] = bool(
        ok(gray_p1) and gp1.get("status") == "ACTIVE" and str(gp1.get("trafficPercent")) == "100")

    low_key, high_key, low_bucket, high_bucket = find_keys()
    res_v1 = http("GET", "/prompt-skills/%s/resolve?bucketKey=%s" % (prompt_code, high_key), None, TOKEN)
    step("resolve_prompt_v1_active", res_v1, "GET /prompt-skills/{code}/resolve?bucketKey=...")
    rv1 = res_v1.get("data") if isinstance(res_v1.get("data"), dict) else {}
    e2e_assertions["resolve_prompt_v1_active_and_traceable"] = bool(
        ok(res_v1) and rv1.get("version") == "1.0.0" and rv1.get("source") == "ACTIVE"
        and rv1.get("traceable") is True and str(rv1.get("bucket")) == str(high_bucket))

    # ---------------- 4) PROMPT v1.1.0：真实评测 + 灰度分流 + 100%
    reg_s2 = http("POST", "/evalops/suites", {
        "code": suite_p2, "name": "D1-12-02 PROMPT v1.1.0 评测套件", "targetType": "PROMPT",
        "targetVersion": "1.1.0", "threshold": 1.0, "cases": prompt_cases}, TOKEN)
    step("register_prompt_v2_eval_suite", reg_s2, "POST /evalops/suites")
    run_p2 = http("POST", "/evalops/suites/%s/run" % suite_p2, None, TOKEN)
    step("run_prompt_v2_eval_suite_real_model", run_p2, "POST /evalops/suites/{code}/run")
    rp2 = run_p2.get("data") if isinstance(run_p2.get("data"), dict) else {}
    rp2_id = rp2.get("runId")
    rp2_report = rp2.get("report") if isinstance(rp2.get("report"), dict) else {}
    prompt_v2_eval_ok = (ok(reg_s2) and ok(run_p2) and rp2.get("status") == "PASSED"
                         and rp2.get("gatePassed") is True and float(str(rp2.get("score") or 0)) >= 1.0
                         and str(rp2_report.get("executed")) == "2" and rp2_report.get("executionMode") == "kernel_model_gateway_executor")
    e2e_assertions["prompt_v2_real_eval_passed"] = prompt_v2_eval_ok
    eval_assertions["prompt_v2_run_passed_via_model_gateway"] = prompt_v2_eval_ok

    reg_p2 = http("POST", "/prompt-skills", {
        "code": prompt_code, "version": "1.1.0", "kind": "PROMPT", "name": "D1-12-02 Prompt v2",
        "content": "你是 OA 助手 v1.1，请简洁回答并标注版本号。", "evalSuite": suite_p2}, TOKEN)
    step("register_prompt_v2_draft", reg_p2, "POST /prompt-skills")
    e2e_assertions["prompt_v2_registered_draft"] = bool(
        ok(reg_p2) and (reg_p2.get("data") or {}).get("status") == "DRAFT")

    sub_p2 = http("POST", "/prompt-skills/%s/1.1.0/eval" % prompt_code, {"evalRunId": rp2_id}, TOKEN)
    step("submit_prompt_v2_eval_with_real_run", sub_p2, "POST /prompt-skills/{code}/1.1.0/eval {evalRunId}")
    e2e_assertions["prompt_v2_submit_eval_passed"] = bool(
        ok(sub_p2) and (sub_p2.get("data") or {}).get("evalStatus") == "PASSED"
        and (sub_p2.get("data") or {}).get("status") == "REVIEWED")

    app_p2 = http("POST", "/prompt-skills/%s/1.1.0/approve" % prompt_code, None, TOKEN)
    step("approve_prompt_v2_gray_10", app_p2, "POST /prompt-skills/{code}/1.1.0/approve")
    ap2 = app_p2.get("data") if isinstance(app_p2.get("data"), dict) else {}
    e2e_assertions["prompt_v2_approve_gray_10"] = bool(
        ok(app_p2) and ap2.get("status") == "GRAY" and str(ap2.get("trafficPercent")) == "10")

    # 灰度分流：bucket<10 命中 v1.1.0(GRAY)，bucket>=10 命中 v1.0.0(ACTIVE)
    res_low = http("GET", "/prompt-skills/%s/resolve?bucketKey=%s" % (prompt_code, low_key), None, TOKEN)
    step("resolve_gray_bucket_in_10", res_low, "GET /prompt-skills/{code}/resolve?bucketKey=%s" % low_key)
    rlow = res_low.get("data") if isinstance(res_low.get("data"), dict) else {}
    e2e_assertions["gray_resolve_bucket_in_10_hits_v2"] = bool(
        ok(res_low) and rlow.get("version") == "1.1.0" and rlow.get("source") == "GRAY"
        and str(rlow.get("bucket")) == str(low_bucket) and low_bucket < 10)

    res_high = http("GET", "/prompt-skills/%s/resolve?bucketKey=%s" % (prompt_code, high_key), None, TOKEN)
    step("resolve_active_bucket_out_10", res_high, "GET /prompt-skills/{code}/resolve?bucketKey=%s" % high_key)
    rhigh = res_high.get("data") if isinstance(res_high.get("data"), dict) else {}
    e2e_assertions["gray_resolve_bucket_out_10_hits_v1"] = bool(
        ok(res_high) and rhigh.get("version") == "1.0.0" and rhigh.get("source") == "ACTIVE"
        and str(rhigh.get("bucket")) == str(high_bucket) and high_bucket >= 10)

    gray_p2 = http("POST", "/prompt-skills/%s/1.1.0/gray" % prompt_code, {"percent": 100}, TOKEN)
    step("gray_prompt_v2_to_100_active", gray_p2, "POST /prompt-skills/{code}/1.1.0/gray {percent:100}")
    gp2 = gray_p2.get("data") if isinstance(gray_p2.get("data"), dict) else {}
    vers_after_p2 = http("GET", "/prompt-skills/versions?code=%s" % prompt_code, None, TOKEN)
    step("versions_after_v2_active", vers_after_p2, "GET /prompt-skills/versions?code=...")
    vlist = vers_after_p2.get("data") if isinstance(vers_after_p2.get("data"), list) else []
    vmap = {str(v.get("version")): v for v in vlist if isinstance(v, dict)}
    e2e_assertions["prompt_v2_active_and_v1_deprecated"] = bool(
        ok(gray_p2) and gp2.get("status") == "ACTIVE" and str(gp2.get("trafficPercent")) == "100"
        and str((vmap.get("1.1.0") or {}).get("status")) == "ACTIVE"
        and str((vmap.get("1.0.0") or {}).get("status")) == "DEPRECATED")

    # ---------------- 5) rollback 回 v1.0.0：计时 + 状态复核
    rb_t0 = time.perf_counter()
    rb = http("POST", "/prompt-skills/%s/rollback?toVersion=1.0.0" % prompt_code, None, TOKEN)
    rb_ms = round((time.perf_counter() - rb_t0) * 1000, 2)
    step("rollback_prompt_to_v1", rb, "POST /prompt-skills/{code}/rollback?toVersion=1.0.0")
    rbd = rb.get("data") if isinstance(rb.get("data"), dict) else {}
    budget_s = rbd.get("rollbackTimeBudgetSeconds")
    e2e_assertions["rollback_to_v1_restores_active_within_budget"] = bool(
        ok(rb) and rbd.get("version") == "1.0.0" and rbd.get("status") == "ACTIVE"
        and str(rbd.get("trafficPercent")) == "100" and rbd.get("rolledBackFrom") == "1.1.0"
        and str(budget_s) == "300" and rb_ms <= 300 * 1000)

    vers_rb = http("GET", "/prompt-skills/versions?code=%s" % prompt_code, None, TOKEN)
    step("versions_after_rollback", vers_rb, "GET /prompt-skills/versions?code=...")
    vlist2 = vers_rb.get("data") if isinstance(vers_rb.get("data"), list) else []
    vmap2 = {str(v.get("version")): v for v in vlist2 if isinstance(v, dict)}
    e2e_assertions["rollback_marks_v2_rolled_back"] = bool(
        ok(vers_rb) and str((vmap2.get("1.0.0") or {}).get("status")) == "ACTIVE"
        and str((vmap2.get("1.1.0") or {}).get("status")) == "ROLLED_BACK"
        and int(str((vmap2.get("1.0.0") or {}).get("trafficPercent") or -1)) == 100)

    res_after_rb = http("GET", "/prompt-skills/%s/resolve?bucketKey=%s" % (prompt_code, low_key), None, TOKEN)
    step("resolve_after_rollback_bucket_in_10", res_after_rb, "GET /prompt-skills/{code}/resolve?bucketKey=%s" % low_key)
    rarb = res_after_rb.get("data") if isinstance(res_after_rb.get("data"), dict) else {}
    e2e_assertions["resolve_after_rollback_returns_v1"] = bool(
        ok(res_after_rb) and rarb.get("version") == "1.0.0" and rarb.get("source") == "ACTIVE"
        and rarb.get("traceable") is True)

    # ---------------- 6) SKILL：评测用例走 Action 网关 dry-run 真实执行
    # 不传 actionVersion：sys_action_definition 表为空，契约来自 spec/actions；
    # 显式传版本会命中 oneDefinition 的 ACTION_VERSION_NOT_FOUND，被 EvalOps 类级事务 catch 后
    # 共享事务已被标记 rollback-only，runSuite 提交抛 UnexpectedRollbackException（500）。
    skill_suite_cases = [{
        "id": "s1", "actionCode": "collab.task.comment.add",
        "args": {"taskId": tmp_task_id, "content": "d11202 eval dryrun"},
        "requestKey": "d11202-eval-skill-%s" % RUN_ID,
        "expected": "DRY_RUN", "match": "contains"}]
    reg_ss = http("POST", "/evalops/suites", {
        "code": suite_sk, "name": "D1-12-02 SKILL v1.0.0 评测套件", "targetType": "SKILL",
        "targetVersion": "1.0.0", "threshold": 1.0, "cases": skill_suite_cases}, TOKEN)
    step("register_skill_eval_suite", reg_ss, "POST /evalops/suites")
    run_sk = http("POST", "/evalops/suites/%s/run" % suite_sk, None, TOKEN)
    step("run_skill_eval_suite_via_action_gateway_dryrun", run_sk, "POST /evalops/suites/{code}/run")
    rsk = run_sk.get("data") if isinstance(run_sk.get("data"), dict) else {}
    rsk_id = rsk.get("runId")
    rsk_report = rsk.get("report") if isinstance(rsk.get("report"), dict) else {}
    skill_eval_ok = (ok(reg_ss) and ok(run_sk) and rsk.get("status") == "PASSED"
                     and rsk.get("gatePassed") is True and float(str(rsk.get("score") or 0)) >= 1.0
                     and str(rsk_report.get("executed")) == "1"
                     and rsk_report.get("executionMode") == "kernel_action_gateway_executor")
    e2e_assertions["skill_real_eval_passed_via_action_dryrun"] = skill_eval_ok
    eval_assertions["skill_run_passed_via_action_gateway"] = skill_eval_ok

    reg_sk = http("POST", "/prompt-skills", {
        "code": skill_code, "version": "1.0.0", "kind": "SKILL", "name": "D1-12-02 Skill v1",
        "content": "{\"skill\":\"d11202\",\"steps\":[\"collab.task.comment.add\"]}", "evalSuite": suite_sk}, TOKEN)
    step("register_skill_draft", reg_sk, "POST /prompt-skills")
    sub_sk = http("POST", "/prompt-skills/%s/1.0.0/eval" % skill_code, {"evalRunId": rsk_id}, TOKEN)
    step("submit_skill_eval_with_real_run", sub_sk, "POST /prompt-skills/{code}/1.0.0/eval {evalRunId}")
    app_sk = http("POST", "/prompt-skills/%s/1.0.0/approve" % skill_code, None, TOKEN)
    step("approve_skill_gray_10", app_sk, "POST /prompt-skills/{code}/1.0.0/approve")
    gray_sk = http("POST", "/prompt-skills/%s/1.0.0/gray" % skill_code, {"percent": 100}, TOKEN)
    step("gray_skill_to_100_active", gray_sk, "POST /prompt-skills/{code}/1.0.0/gray {percent:100}")
    gsk = gray_sk.get("data") if isinstance(gray_sk.get("data"), dict) else {}
    res_sk = http("GET", "/prompt-skills/%s/resolve?bucketKey=%s" % (skill_code, low_key), None, TOKEN)
    step("resolve_skill_active", res_sk, "GET /prompt-skills/{code}/resolve?bucketKey=...")
    rskd = res_sk.get("data") if isinstance(res_sk.get("data"), dict) else {}
    e2e_assertions["skill_submit_eval_approve_active_resolve"] = bool(
        ok(reg_sk) and ok(sub_sk) and ok(app_sk) and ok(gray_sk) and gsk.get("status") == "ACTIVE"
        and (sub_sk.get("data") or {}).get("evalStatus") == "PASSED"
        and ok(res_sk) and rskd.get("version") == "1.0.0" and rskd.get("source") == "ACTIVE"
        and rskd.get("traceable") is True)

    # ---------------- 7) psql 回读
    skill_rows = psql_json(
        "select coalesce(json_agg(t order by t.ps_id), '[]'::json) from ("
        "select ps_id, code, name, kind, version, eval_suite, eval_status, eval_score, traffic_percent, "
        "status, checksum, approved_by, rolled_back_from, "
        "to_char(created_at,'YYYY-MM-DD HH24:MI:SS') as created_at "
        "from sys_prompt_skill where tenant_id='000000' and code in ('" + prompt_code + "','" + skill_code + "') "
        "order by ps_id) t")
    run_ids = [x for x in (rp1_id, rp2_id, rsk_id) if x is not None]
    run_rows = psql_json(
        "select coalesce(json_agg(t order by t.run_id), '[]'::json) from ("
        "select run_id, suite_code, target_type, target_version, status, score, gate_passed, "
        "report_json, to_char(created_at,'YYYY-MM-DD HH24:MI:SS') as created_at "
        "from sys_eval_run where tenant_id='000000' and run_id in (" + ",".join(str(int(x)) for x in run_ids) + ")) t"
        ) if run_ids else {"ok": False, "rows": []}
    trace_rows = psql_json(
        "select coalesce(json_agg(t order by t.event_id desc), '[]'::json) from ("
        "select event_id, action, target, result, detail, to_char(occurred_at,'YYYY-MM-DD HH24:MI:SS') as occurred_at "
        "from sys_ops_action_event where tenant_id='000000' and action='prompt.resolve' "
        "and target in ('" + prompt_code + "','" + skill_code + "') order by event_id desc limit 20) t")
    srows = skill_rows.get("rows") or []
    rrows = run_rows.get("rows") or []
    trows = trace_rows.get("rows") or []
    smap = {(r.get("code"), str(r.get("version"))): r for r in srows if isinstance(r, dict)}
    rmap = {int(r.get("run_id")): r for r in rrows if isinstance(r, dict) and r.get("run_id") is not None}
    db_ok = bool(skill_rows.get("ok") and run_rows.get("ok") and trace_rows.get("ok"))
    e2e_assertions["db_readback_prompt_skill_consistent"] = bool(
        db_ok
        and (smap.get((prompt_code, "1.0.0")) or {}).get("status") == "ACTIVE"
        and str((smap.get((prompt_code, "1.0.0")) or {}).get("traffic_percent")) == "100"
        and (smap.get((prompt_code, "1.1.0")) or {}).get("status") == "ROLLED_BACK"
        and (smap.get((skill_code, "1.0.0")) or {}).get("status") == "ACTIVE"
        and (smap.get((skill_code, "1.0.0")) or {}).get("eval_status") == "PASSED")
    key_p1 = int(str(rp1_id)) if rp1_id is not None else -1
    key_p2 = int(str(rp2_id)) if rp2_id is not None else -1
    key_sk = int(str(rsk_id)) if rsk_id is not None else -1
    eval_assertions["eval_runs_persisted_with_real_report"] = bool(
        db_ok and key_p1 in rmap and key_p2 in rmap and key_sk in rmap
        and rmap.get(key_p1, {}).get("status") == "PASSED"
        and rmap.get(key_p2, {}).get("status") == "PASSED"
        and rmap.get(key_sk, {}).get("status") == "PASSED"
        and float(str(rmap.get(key_p1, {}).get("score") or 0)) >= 1.0
        and "kernel_model_gateway_executor" in str(rmap.get(key_p1, {}).get("report_json") or "")
        and "kernel_action_gateway_executor" in str(rmap.get(key_sk, {}).get("report_json") or ""))
    e2e_assertions["resolve_trace_rows_persisted"] = bool(db_ok and len(trows) >= 4)

    e2e_status = "passed" if all(e2e_assertions.values()) else "failed"
    eval_status = "passed" if all(eval_assertions.values()) else "failed"

    e_e2e = {
        "task": "D1-12-02",
        "check": "E-E2E Prompt/Skill 注册-评测-灰度-回滚",
        "status": e2e_status,
        "executionKind": "live_http_e2e",
        "httpE2e": True,
        "dbE2e": bool(db_ok),
        "browserE2e": False,
        **meta,
        "promptCode": prompt_code,
        "skillCode": skill_code,
        "evalSuites": {"promptV1": suite_p1, "promptV2": suite_p2, "skill": suite_sk},
        "evalRunIds": {"promptV1": rp1_id, "promptV2": rp2_id, "skill": rsk_id},
        "grayBuckets": {"lowKey": low_key, "lowBucket": low_bucket,
                        "highKey": high_key, "highBucket": high_bucket},
        "rollback": {"elapsedMs": rb_ms, "budgetSeconds": budget_s,
                     "rolledBackFrom": rbd.get("rolledBackFrom"),
                     "version": rbd.get("version"), "status": rbd.get("status")},
        "steps": steps,
        "assertions": e2e_assertions,
        "dbReadback": {"sys_prompt_skill": skill_rows, "sys_eval_run": run_rows,
                       "sys_ops_action_event": trace_rows},
        "requestSummary": {"totalHttpCalls": len(HTTP_LOG),
                           "httpErrors": sum(1 for x in HTTP_LOG if x["http"] != 200),
                           "rateLimited429Retries": sum(int(x.get("retry429") or 0) for x in HTTP_LOG)},
        "measurement": "真实 HTTP 调用 8083 在线服务：/evalops/suites 注册并运行 PROMPT(v1/v1.1) 与 SKILL 评测套件"
                       "（PROMPT 用例经模型网关真实调用上游模型；SKILL 用例经 Action 网关 dry-run 真实执行），"
                       "/prompt-skills 注册版本、提交真实 evalRunId 回填评分、approve 进入 10% 灰度、gray 100% 全量、"
                       "resolve 按 bucketKey 分流断言、rollback 计时回滚；psql 回读 sys_prompt_skill / sys_eval_run / "
                       "sys_ops_action_event",
        "notCovered": [
            "浏览器/前端页面未纳入本卡 E2E（browserE2e=false）",
            "rollback 计时为 8083 HTTP 实测耗时，未做故障注入与并发回滚压测",
        ],
        "knownDefects": [
            "EvalOpsActionService 为类级 @Transactional：executeSuite 的 action 用例在 try/catch 中调用 actionGateway.invoke，"
            "一旦 Action 网关抛异常（如显式传 actionVersion 命中 sys_action_definition 空表返回 ACTION_VERSION_NOT_FOUND），"
            "共享事务被标记 rollback-only，即使 catch 后 runSuite 提交仍抛 UnexpectedRollbackException，"
            "导致 HTTP 200/code 500 且 sys_eval_run 无记录（本次未改 Java，改为不传 actionVersion 由 spec 契约解析验证通过）",
            "sys_action_definition 表为空，Action 契约实际由 spec/actions 文件加载；显式按版本号解析会失败",
        ],
    }
    e_eval = {
        "task": "D1-12-02",
        "check": "E-EVAL Prompt/Skill 评测运行与评分门禁",
        "status": eval_status,
        "executionKind": "live_evalops_model_and_action_execution",
        **meta,
        "runs": [
            {"role": "prompt_v1", "suite": suite_p1, "runId": rp1_id,
             "api": rp1, "db": rmap.get(int(rp1_id)) if rp1_id is not None else None,
             "cases": prompt_cases},
            {"role": "prompt_v2", "suite": suite_p2, "runId": rp2_id,
             "api": rp2, "db": rmap.get(int(rp2_id)) if rp2_id is not None else None,
             "cases": prompt_cases},
            {"role": "skill_v1", "suite": suite_sk, "runId": rsk_id,
             "api": rsk, "db": rmap.get(int(rsk_id)) if rsk_id is not None else None,
             "cases": skill_suite_cases},
        ],
        "assertions": eval_assertions,
        "dbReadback": {"sys_eval_run": run_rows, "sys_prompt_skill": skill_rows},
        "measurement": "真实运行 EvalOps：PROMPT 套件用例无 actual 且带 prompt/input，由 EvalOps 真实调用模型网关上游模型"
                       "并断言输出（report.executionMode=kernel_model_gateway_executor、executed=2）；"
                       "SKILL 套件用例带 actionCode，由 EvalOps 通过 Action 网关 dry-run 真实执行"
                       "（executionMode=kernel_action_gateway_executor、executed=1）；评分与 gatePassed 均落库 sys_eval_run，"
                       "PromptSkill.submitEval 只接受真实 evalRunId 回填",
        "notCovered": [
            "未覆盖 AGENT/WORKFLOW 目标类型评测套件的真实执行（非本卡 Prompt/Skill 取证范围）",
            "PROMPT 评测用例数量为 2 条，仅验证评测门禁链路真实性，不构成模型质量基准",
        ],
        "knownDefects": [
            "EvalOpsActionService 类级 @Transactional + executeSuite action 分支 catch 异常会导致事务 rollback-only，"
            "runSuite 提交抛 UnexpectedRollbackException（500 且 sys_eval_run 无记录）；本次 SKILL 用例不传 actionVersion 规避",
        ],
    }
    files = [dump("e_e2e.json", e_e2e), dump("live_e_e2e.json", e_e2e),
             dump("e_eval.json", e_eval), dump("live_e_eval.json", e_eval)]
    print("[d11202] e2e_status=%s eval_status=%s" % (e2e_status, eval_status))
    print("[d11202] e2e_assertions=" + json.dumps(e2e_assertions, ensure_ascii=False))
    print("[d11202] eval_assertions=" + json.dumps(eval_assertions, ensure_ascii=False))
    print("[d11202] runs p1=%s p2=%s skill=%s rollbackMs=%s" % (rp1_id, rp2_id, rsk_id, rb_ms))
    print("[d11202] httpCalls=%d errors=%d" % (len(HTTP_LOG), sum(1 for x in HTTP_LOG if x["http"] != 200)))
    print("[d11202] files=" + json.dumps(files, ensure_ascii=False))
    return 0 if e2e_status == "passed" and eval_status == "passed" else 1


if __name__ == "__main__":
    raise SystemExit(main())
