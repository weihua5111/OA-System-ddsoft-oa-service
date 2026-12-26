#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-14-01 EvalOps：Golden Set、评测门禁、Trace 重放、24h 失败样本、历史仿真与真实延迟测量。

真实 HTTP 调用 8083 在线服务（Bearer 鉴权）+ psql 回读：
  POST /evalops/suites                 注册 PROMPT 评测套件（真实模型用例）
  POST /evalops/suites/{code}/run      EvalOps 经内核 Model Gateway 真实调用模型执行并判定
  GET  /evalops/gate                   运行前拒绝 / 运行后放行 / 失败套件拒绝
  POST /evalops/runs/{runId}/replay    按套件真实重跑并比对结果指纹
  GET  /evalops/failures               失败样本（OPEN、dueAt=+24h、overdue=false）
  POST /evalops/simulate               逐条事件重放，独立两次调用比对确定性摘要
  PERF：测量 /evalops/simulate 与 /evalops/runs/{id}/replay 的真实调用延迟分布。

诚实边界：失败样本 24h 到期后的自动回归调度由后台 EvalFailureRegressionScheduler 承载（本轮无法实等 24h，
也不运行 mvn；d1-14-evalops.md 记录其单测覆盖），本轮真实验证失败样本落库、dueAt=+24h 与 OPEN 列表读取。
"""
from __future__ import annotations

import concurrent.futures
import datetime
import json
import os
import statistics
import subprocess
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EVIDENCE = ROOT / "evidence"
BASE = "http://127.0.0.1:8083"
PSQL = os.environ.get("PSQL_BIN", r"D:\Program Files\PostgreSQL\18\bin\psql.exe")
PG = {
    "host": "127.0.0.1", "port": "5432", "user": "postgres",
    "db": "postgres", "password": os.environ.get("PGPASSWORD") or "1258zaq",
}
LOGIN_BODY = json.dumps({
    "clientId": "428a8310cd442757ae699df5d894f051",
    "grantType": "password", "tenantId": "000000",
    "username": "admin", "password": "admin123",
}).encode("utf-8")

TOKEN = None
_RATE_LOCK = threading.Lock()
_LAST_REQ = [0.0]
MIN_INTERVAL = 0.12


def now() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def as_int(x):
    try:
        return int(str(x))
    except (TypeError, ValueError):
        return None


def login() -> str:
    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN_BODY,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=30) as r:
        return json.loads(r.read().decode("utf-8"))["data"]["access_token"]


def _throttle() -> None:
    with _RATE_LOCK:
        wait = MIN_INTERVAL - (time.perf_counter() - _LAST_REQ[0])
        if wait > 0:
            time.sleep(wait)
        _LAST_REQ[0] = time.perf_counter()


def call(method: str, path: str, body=None, token: str = "DEFAULT", timeout: float = 120.0,
         throttle: bool = False) -> dict:
    tok = TOKEN if token == "DEFAULT" else token
    data = None if body is None else json.dumps(body, ensure_ascii=False).encode("utf-8")
    headers = {}
    if tok:
        headers["Authorization"] = "Bearer " + tok
    if data is not None:
        headers["Content-Type"] = "application/json"
    out: dict = {}
    attempts = 0
    for i in range(6):
        attempts = i + 1
        if throttle:
            _throttle()
        t0 = time.perf_counter()
        req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
        try:
            with urllib.request.urlopen(req, timeout=timeout) as r:
                raw = r.read().decode("utf-8", "replace")
                ms = round((time.perf_counter() - t0) * 1000, 3)
                try:
                    j = json.loads(raw)
                except ValueError:
                    j = {"_raw": raw[:500]}
                out = {"http": r.status, "code": j.get("code"), "msg": j.get("msg"),
                       "data": j.get("data"), "ms": ms}
        except urllib.error.HTTPError as e:
            raw = e.read().decode("utf-8", "replace")
            ms = round((time.perf_counter() - t0) * 1000, 3)
            try:
                j = json.loads(raw)
            except ValueError:
                j = {"_raw": raw[:500]}
            out = {"http": e.code, "code": j.get("code"), "msg": j.get("msg"),
                   "data": j.get("data"), "ms": ms}
        except Exception as e:  # noqa: BLE001
            out = {"http": 0, "code": None, "msg": "%s: %s" % (type(e).__name__, e),
                   "data": None, "ms": round((time.perf_counter() - t0) * 1000, 3)}
        if out.get("http") != 429:
            break
        time.sleep(1.0)
    out["attempts"] = attempts
    return out


def ok(r: dict) -> bool:
    return r.get("http") == 200 and r.get("code") == 200


def psql(sql: str) -> list[list[str]]:
    env = dict(os.environ)
    env["PGPASSWORD"] = PG["password"]
    env["PGCLIENTENCODING"] = "UTF8"
    p = subprocess.run([PSQL, "-h", PG["host"], "-p", PG["port"], "-U", PG["user"],
                        "-d", PG["db"], "-t", "-A", "-F", "|", "-c", sql],
                       capture_output=True, text=True, encoding="utf-8", errors="replace",
                       env=env, timeout=60)
    if p.returncode != 0:
        return [["_psql_error", p.stderr.strip()[:300]]]
    return [line.split("|") for line in p.stdout.splitlines() if line.strip()]


def pct(sorted_vals: list[float], p: float) -> float:
    if not sorted_vals:
        return 0.0
    return sorted_vals[min(len(sorted_vals) - 1, int(len(sorted_vals) * p))]


def stats_of(values: list[float]) -> dict:
    s = sorted(values)
    if not s:
        return {"samples": 0}
    return {
        "samples": len(s),
        "min": round(s[0], 3),
        "p50": round(pct(s, 0.50), 3),
        "p95": round(pct(s, 0.95), 3),
        "p99": round(pct(s, 0.99), 3),
        "max": round(s[-1], 3),
        "mean": round(statistics.fmean(s), 3),
    }


def dump(task: str, name: str, obj) -> None:
    p = EVIDENCE / task / name
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def apply_summary(eval_art: dict, perf_art: dict, resolved: bool) -> None:
    sp = EVIDENCE / "D1-14-01" / "summary.json"
    s = json.loads(sp.read_text(encoding="utf-8-sig"))
    if resolved:
        original = s.get("overclaim")
        s["evidenceSummary"] = {
            "e_contract": "passed",
            "e_doc": "passed",
            "e_eval": "passed",
            "e_perf": "passed",
        }
        s["evidenceGrade"] = "E-A"
        s["evidenceConfidence"] = "high"
        s["gradedAt"] = "2026-12-25"
        s["gradedBy"] = ("scripts/ai-native/live_d11401_evalops.py 真实运行复核"
                         "（真实模型评测 + 仿真/回放延迟测量 + psql 回读，2026-12-25）")
        s["method"] = (
            "真实 HTTP 调用 8083 在线服务 + psql 回读：注册 PROMPT 套件并由 /evalops/suites/{code}/run "
            "经内核 Model Gateway 真实调用模型执行（通过/失败双套件）、门禁运行前后判定、"
            "/evalops/runs/{id}/replay 真实重跑并比对指纹、/evalops/failures 校验失败样本 dueAt=+24h、"
            "/evalops/simulate 逐条重放与跨请求确定性摘要；e_perf.json 为 simulate 16 样本与 replay 真实模型重跑的延迟分布。")
        if original:
            s["overclaimResolved"] = {
                "at": now(),
                "original": original,
                "resolution": ("e_eval.json 已由真实 EvalOps 套件运行/门禁/重放/失败样本/仿真执行产物替代硬编码字面量；"
                               "e_perf.json 已由 simulate 与 replay 真实调用延迟分布替代 O(n) 口头声明；"
                               "失败样本 24h 到期后的后台自动回归调度未实等，已在 notCovered 如实标注。"),
                "artifacts": ["evidence/D1-14-01/e_eval.json", "evidence/D1-14-01/e_perf.json"],
                "assertions": eval_art.get("assertions"),
            }
            s.pop("overclaim", None)
        s["regradeResolution"] = {
            "at": now(),
            "from": "E-B",
            "to": "E-A",
            "basis": "E-EVAL 与 E-PERF 声明维度均已真实执行并落盘：真实 EvalOps 执行链与性能测量",
            "script": "scripts/ai-native/live_d11401_evalops.py",
            "artifacts": ["evidence/D1-14-01/e_eval.json", "evidence/D1-14-01/e_perf.json"],
        }
        s["liveEvidence"] = {
            "generatedAt": eval_art["timestamp"],
            "artifacts": ["e_eval.json", "e_perf.json"],
            "script": "scripts/ai-native/live_d11401_evalops.py",
            "summary": eval_art.get("summary"),
            "perfSummary": perf_art.get("summary"),
            "assertions": eval_art.get("assertions"),
            "notCovered": eval_art.get("notCovered"),
            "note": "真实 HTTP + psql 回读运行产物（本次重写 e_eval.json / e_perf.json）",
        }
    else:
        s["liveEvidence"] = {
            "generatedAt": eval_art["timestamp"],
            "artifacts": ["e_eval.json", "e_perf.json"],
            "script": "scripts/ai-native/live_d11401_evalops.py",
            "assertions": eval_art.get("assertions"),
            "perfStatus": perf_art.get("status"),
            "note": "存在未通过的断言或压测失败，未上调 evidenceGrade",
        }
    sp.write_text(json.dumps(s, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def main() -> int:
    global TOKEN
    TOKEN = login()
    suffix = str(int(time.time()))
    v_pass = "d11401-pass-%s" % suffix
    v_fail = "d11401-fail-%s" % suffix
    suite_pass = "d11401-suite-pass-%s" % suffix
    suite_fail = "d11401-suite-fail-%s" % suffix
    steps = []

    def rec(name: str, r: dict, method: str, path: str, body=None) -> dict:
        steps.append({
            "step": name,
            "request": {"method": method, "path": path, "body": body},
            "response": {"http": r.get("http"), "code": r.get("code"), "msg": r.get("msg"),
                         "ms": r.get("ms"), "data": r.get("data")},
        })
        return r

    # 1) 门禁运行前：无评测 run -> 拒绝
    gate_before = rec("gate_before_run", call(
        "GET", "/evalops/gate?targetType=PROMPT&targetVersion=%s" % v_pass),
        "GET", "/evalops/gate?targetType=PROMPT&targetVersion=%s" % v_pass)

    # 2) 注册通过套件（2 条真实模型用例）
    pass_cases = [
        {"id": "p1", "prompt": "请只输出数字：1+1 等于几？", "expected": "2", "match": "contains"},
        {"id": "p2", "prompt": "请只输出三个字：通过", "expected": "通过", "match": "contains"},
    ]
    suite_pass_body = {
        "code": suite_pass, "name": "EvalOps 真实模型评测通过套件",
        "targetType": "PROMPT", "targetVersion": v_pass, "threshold": 1.0, "cases": pass_cases,
    }
    suite_pass_reg = rec("register_pass_suite", call("POST", "/evalops/suites", suite_pass_body),
                         "POST", "/evalops/suites", suite_pass_body)

    # 3) 真实运行通过套件
    run_pass_r = rec("run_pass_suite", call("POST", "/evalops/suites/%s/run" % suite_pass),
                     "POST", "/evalops/suites/%s/run" % suite_pass)
    run_pass = run_pass_r.get("data") or {}
    run_id = as_int(run_pass.get("runId"))
    pass_report = run_pass.get("report") if isinstance(run_pass.get("report"), dict) else {}
    pass_failures = run_pass.get("failures") if isinstance(run_pass.get("failures"), list) else []

    # 4) 门禁运行后：通过 -> 放行
    gate_after = rec("gate_after_pass_run", call(
        "GET", "/evalops/gate?targetType=PROMPT&targetVersion=%s" % v_pass),
        "GET", "/evalops/gate?targetType=PROMPT&targetVersion=%s" % v_pass)

    # 5) 重放：按套件真实重跑并比对指纹
    replay_r = rec("replay_pass_run", call("POST", "/evalops/runs/%s/replay" % run_id),
                   "POST", "/evalops/runs/%s/replay" % run_id)
    replay_data = replay_r.get("data") or {}
    replay_run_id = as_int(replay_data.get("runId"))

    # 6) 失败套件：真实模型输出必然不匹配 expected -> 失败样本 + 24h dueAt
    fail_cases = [{
        "id": "bad1", "prompt": "请只输出数字：1+1 等于几？",
        "expected": "绝不可能匹配的字符串XYZ", "match": "contains",
    }]
    suite_fail_body = {
        "code": suite_fail, "name": "EvalOps 失败样本套件",
        "targetType": "PROMPT", "targetVersion": v_fail, "threshold": 1.0, "cases": fail_cases,
    }
    suite_fail_reg = rec("register_fail_suite", call("POST", "/evalops/suites", suite_fail_body),
                         "POST", "/evalops/suites", suite_fail_body)
    run_fail_r = rec("run_fail_suite", call("POST", "/evalops/suites/%s/run" % suite_fail),
                     "POST", "/evalops/suites/%s/run" % suite_fail)
    run_fail = run_fail_r.get("data") or {}
    fail_run_id = as_int(run_fail.get("runId"))
    fail_failures = run_fail.get("failures") if isinstance(run_fail.get("failures"), list) else []
    fail_report = run_fail.get("report") if isinstance(run_fail.get("report"), dict) else {}
    gate_fail = rec("gate_failed_version", call(
        "GET", "/evalops/gate?targetType=PROMPT&targetVersion=%s" % v_fail),
        "GET", "/evalops/gate?targetType=PROMPT&targetVersion=%s" % v_fail)

    # 7) 失败样本列表（OPEN）与 24h 窗口校验
    failures_r = rec("list_open_failures", call("GET", "/evalops/failures?status=OPEN"),
                     "GET", "/evalops/failures?status=OPEN")
    failures_list = failures_r.get("data") if isinstance(failures_r.get("data"), list) else []
    our_failure = None
    for f in failures_list:
        if isinstance(f, dict) and as_int(f.get("runId")) == fail_run_id:
            our_failure = f
            break
    due_hours = None
    if our_failure and our_failure.get("dueAt"):
        try:
            due = datetime.datetime.fromisoformat(str(our_failure["dueAt"]))
            due_hours = round((due - datetime.datetime.now()).total_seconds() / 3600.0, 3)
        except ValueError:
            due_hours = None

    # 8) 历史仿真：两次独立请求同一事件集，验证计数与确定性摘要
    events = [
        {"type": "agent.execute", "status": "SUCCESS"},
        {"type": "agent.execute", "status": "OK"},
        {"type": "prompt.approve", "status": "PASSED"},
        {"type": "workflow.publish", "status": "COMPLETED"},
        {"type": "model.route", "status": "DONE"},
        {"type": "agent.execute", "status": "FAILED", "error": "timeout"},
        {"type": "prompt.approve", "success": False},
        {"type": "workflow.publish", "result": "ERROR"},
    ]
    sim1_r = rec("simulate_first", call("POST", "/evalops/simulate", events), "POST", "/evalops/simulate", events)
    sim2_r = rec("simulate_second", call("POST", "/evalops/simulate", events), "POST", "/evalops/simulate", events)
    sim1 = sim1_r.get("data") or {}
    sim2 = sim2_r.get("data") or {}
    sim1_summary = sim1.get("summary") if isinstance(sim1.get("summary"), dict) else {}
    sim2_summary = sim2.get("summary") if isinstance(sim2.get("summary"), dict) else {}

    # 9) DB 回读
    db_run_pass = psql(
        "select run_id,suite_code,target_type,target_version,status,score,gate_passed,report_json::text "
        "from sys_eval_run where run_id=%s;" % run_id) if run_id else []
    db_run_fail = psql(
        "select run_id,suite_code,target_type,target_version,status,score,gate_passed,failures_json::text "
        "from sys_eval_run where run_id=%s;" % fail_run_id) if fail_run_id else []
    db_replay = psql(
        "select run_id,suite_code,status,score,gate_passed,coalesce(replay_of::text,''),coalesce(trace_ref,'') "
        "from sys_eval_run where run_id=%s;" % replay_run_id) if replay_run_id else []
    db_suite_pass = psql(
        "select code,target_type,target_version,gate_threshold,cases_json::text "
        "from sys_eval_suite where code='%s';" % suite_pass)
    db_suite_fail = psql(
        "select code,target_type,target_version,gate_threshold,cases_json::text "
        "from sys_eval_suite where code='%s';" % suite_fail)

    db_pass_ok = bool(db_run_pass and len(db_run_pass[0]) >= 7
                      and db_run_pass[0][4] == "PASSED" and db_run_pass[0][6] == "t")
    db_fail_ok = bool(db_run_fail and len(db_run_fail[0]) >= 7
                      and db_run_fail[0][4] == "FAILED" and db_run_fail[0][6] == "f")
    db_replay_ok = bool(db_replay and len(db_replay[0]) >= 6
                        and as_int(db_replay[0][5]) == run_id and db_replay[0][2] == "PASSED")

    gate_before_d = gate_before.get("data") or {}
    gate_after_d = gate_after.get("data") or {}
    gate_fail_d = gate_fail.get("data") or {}
    assertions = {
        "gate_before_run_denied": ok(gate_before) and gate_before_d.get("allowed") is False
        and gate_before_d.get("reason") == "no_eval_run",
        "suite_registered_with_real_cases": ok(suite_pass_reg)
        and str((suite_pass_reg.get("data") or {}).get("cases")) == "2"
        and ok(suite_fail_reg) and str((suite_fail_reg.get("data") or {}).get("cases")) == "1",
        "pass_run_real_model_execution_passed": ok(run_pass_r) and run_pass.get("status") == "PASSED"
        and run_pass.get("gatePassed") is True and float(run_pass.get("score") or 0) >= 1.0
        and pass_report.get("executionMode") == "kernel_model_gateway_executor"
        and str(pass_report.get("executed")) == "2" and str(pass_report.get("suppliedActual")) == "0"
        and len(pass_failures) == 0,
        "db_persisted_suite_and_run": db_pass_ok and db_fail_ok
        and bool(db_suite_pass and '"id":"p1"' in db_suite_pass[0][4].replace(" ", "")),
        "gate_after_pass_run_allowed": ok(gate_after) and gate_after_d.get("allowed") is True
        and as_int(gate_after_d.get("runId")) == run_id
        and gate_after_d.get("reason") == "eval_gate_passed",
        "replay_real_suite_rerun_reproducible": ok(replay_r)
        and as_int(replay_data.get("replayOf")) == run_id
        and replay_run_id is not None and replay_run_id != run_id
        and replay_data.get("replayMode") == "suite-rerun"
        and replay_data.get("traceConsumed") is False
        and replay_data.get("reproducible") is True
        and (replay_data.get("diff") or []) == []
        and db_replay_ok,
        "fail_suite_real_model_execution_failed": ok(run_fail_r) and run_fail.get("status") == "FAILED"
        and run_fail.get("gatePassed") is False and float(run_fail.get("score") or 1) == 0.0
        and fail_report.get("executionMode") == "kernel_model_gateway_executor"
        and bool(fail_failures) and fail_failures[0].get("reasonCode") == "ASSERTION_FAILED",
        "gate_failed_version_denied": ok(gate_fail) and gate_fail_d.get("allowed") is False
        and as_int(gate_fail_d.get("runId")) == fail_run_id
        and gate_fail_d.get("reason") == "eval_gate_failed",
        "failure_due_at_24h_window": bool(our_failure)
        and due_hours is not None and 23.5 <= due_hours <= 24.5
        and our_failure.get("overdue") is False
        and as_int(our_failure.get("regressionWindowHours")) == 24
        and our_failure.get("status") == "OPEN"
        and our_failure.get("reasonCode") == "ASSERTION_FAILED",
        "simulate_real_event_replay_deterministic": ok(sim1_r) and ok(sim2_r)
        and as_int(sim1.get("replayed")) == 8
        and as_int(sim1_summary.get("success")) == 5
        and as_int(sim1_summary.get("failed")) == 3
        and sim1.get("reproducible") is True
        and bool(sim1.get("deterministicDigest"))
        and sim1.get("deterministicDigest") == sim2.get("deterministicDigest")
        and sim1_summary == sim2_summary,
    }
    eval_passed = all(bool(v) for v in assertions.values())

    eval_summary = {
        "passSuite": {"code": suite_pass, "targetVersion": v_pass, "runId": run_id,
                      "status": run_pass.get("status"), "score": run_pass.get("score"),
                      "report": pass_report},
        "failSuite": {"code": suite_fail, "targetVersion": v_fail, "runId": fail_run_id,
                      "status": run_fail.get("status"), "score": run_fail.get("score"),
                      "report": fail_report, "failures": fail_failures},
        "replay": {"runId": replay_run_id, "replayOf": replay_data.get("replayOf"),
                   "reproducible": replay_data.get("reproducible"),
                   "replayMode": replay_data.get("replayMode"),
                   "traceConsumed": replay_data.get("traceConsumed"),
                   "baselineFingerprint": replay_data.get("baselineFingerprint"),
                   "replayFingerprint": replay_data.get("replayFingerprint")},
        "failureDueInHours": due_hours,
        "simulateDigest": sim1.get("deterministicDigest"),
        "simulateSummary": sim1_summary,
        "simulateReproducible": sim1.get("reproducible"),
    }
    e_eval = {
        "task": "D1-14-01",
        "check": "E-EVAL EvalOps GoldenSet/门禁/重放/24h失败样本/历史仿真（真实 HTTP + psql 回读）",
        "status": "passed" if eval_passed else "failed",
        "timestamp": now(),
        "base": BASE,
        "script": "scripts/ai-native/live_d11401_evalops.py",
        "summary": eval_summary,
        "steps": steps,
        "dbReadback": {
            "passSuite": db_suite_pass, "failSuite": db_suite_fail,
            "passRun": db_run_pass, "failRun": db_run_fail, "replayRun": db_replay,
        },
        "assertions": assertions,
        "notCovered": [
            "失败样本到期 24h 后的后台自动回归（EvalFailureRegressionScheduler）未在本次真实等待到点触发；"
            "本轮真实验证了失败样本落库、dueAt=+24h、overdue=false 与 OPEN 列表读取，调度器逻辑以 d1-14-evalops.md 记录的单测为准（mvn 由父会话统一执行）",
            "trace 回放语义为按评测套件真实重跑（replayMode=suite-rerun, traceConsumed=false），未消费 trace 事件逐条回放",
            "门禁接线到其他上线路径（PromptSkill/ModelGateway/DigitalEmployee）由各自卡片证据覆盖，本卡验证 EvalOps 自身 API",
        ],
        "note": "套件与 run 使用唯一后缀；得分/门禁/失败样本/仿真计数均来自本次真实响应与 sys_eval_run/sys_eval_suite 回读。",
    }
    dump("D1-14-01", "e_eval.json", e_eval)

    # ---------------- PERF：simulate 并发延迟 + replay 真实重跑延迟 ----------------
    sim_events = [{"type": "agent.execute", "status": "SUCCESS" if i % 3 != 0 else "FAILED",
                   "index": i} for i in range(120)]

    def sim_once(_):
        return call("POST", "/evalops/simulate", sim_events, throttle=True)

    t0 = time.perf_counter()
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as ex:
        sim_results = list(ex.map(sim_once, range(16)))
    sim_elapsed = (time.perf_counter() - t0) * 1000
    sim_ok = [r for r in sim_results if ok(r)]
    sim_lats = [r["ms"] for r in sim_ok]
    sim_internal = [as_float_safe((r.get("data") or {}).get("simulationTimeMs")) for r in sim_ok]
    sim_internal = [float(x) for x in sim_internal if x is not None]

    replay_lats = []
    replay_errors = []
    replay_repro = []
    for _ in range(3):
        rr = call("POST", "/evalops/runs/%s/replay" % run_id, throttle=True)
        if ok(rr):
            replay_lats.append(rr["ms"])
            replay_repro.append((rr.get("data") or {}).get("reproducible"))
        else:
            replay_errors.append({"http": rr.get("http"), "code": rr.get("code"), "msg": rr.get("msg")})

    def _sum_errs(results):
        errs = [r for r in results if not ok(r)]
        defects = sum(1 for r in errs if r.get("http") == 0 or int(r.get("http") or 0) >= 500)
        return len(errs), defects

    sim_errors, sim_defects = _sum_errs(sim_results)
    replay_err_n = len(replay_errors)
    replay_defects = sum(1 for e in replay_errors if e.get("http") == 0 or int(e.get("http") or 0) >= 500)
    sim_stats = stats_of(sim_lats)
    replay_stats = stats_of(replay_lats)
    sim_budget_ok = sim_stats.get("samples", 0) > 0 and sim_stats.get("p95", 0) <= 300.0
    # 回放包含真实模型重跑，预算按 30s
    replay_budget_ok = replay_stats.get("samples", 0) > 0 and replay_stats.get("p95", 0) <= 30000.0
    perf_passed = (sim_errors == 0 and sim_defects == 0 and replay_err_n == 0 and replay_defects == 0
                   and sim_budget_ok and replay_budget_ok and all(x is True for x in replay_repro))
    e_perf = {
        "task": "D1-14-01",
        "check": "E-PERF EvalOps 历史仿真与 Trace 重放真实调用延迟测量",
        "status": "passed" if perf_passed else "failed",
        "scope": "真实 HTTP 调用 8083 在线服务测量延迟：POST /evalops/simulate（每次 120 条事件，2 并发 × 8 轮共 16 样本）"
                 "与 POST /evalops/runs/{id}/replay（真实模型重跑套件，3 样本）",
        "timestamp": now(),
        "base": BASE,
        "script": "scripts/ai-native/live_d11401_evalops.py",
        "simulate": {
            "endpoint": "POST /evalops/simulate",
            "eventsPerRequest": len(sim_events),
            "concurrency": 2,
            "samples": len(sim_results),
            "successSamples": len(sim_ok),
            "errors": sim_errors,
            "defects": sim_defects,
            "durationMs": round(sim_elapsed, 2),
            "throughputRps": round(len(sim_ok) / (sim_elapsed / 1000), 2) if sim_elapsed > 0 else 0,
            "latencyMs": sim_stats,
            "internalSimulationTimeMs": stats_of(sim_internal),
            "budgetP95Ms": 300.0,
            "budgetOk": sim_budget_ok,
        },
        "replay": {
            "endpoint": "POST /evalops/runs/%s/replay" % run_id,
            "samples": len(replay_lats) + replay_err_n,
            "successSamples": len(replay_lats),
            "errors": replay_err_n,
            "defects": replay_defects,
            "latencyMs": replay_stats,
            "reproducibleFlags": replay_repro,
            "errorDetails": replay_errors,
            "budgetP95Ms": 30000.0,
            "budgetOk": replay_budget_ok,
            "note": "每次 replay 为真实模型重新执行套件（suite-rerun），延迟天然包含上游模型耗时",
        },
        "samples": len(sim_results) + len(replay_lats) + replay_err_n,
        "errors": sim_errors + replay_err_n,
        "defect_5xx_or_timeout": sim_defects + replay_defects,
        "budget_p95_ms": 300.0,
        "budget_p99_ms": 800.0,
        "measurement": "真实 HTTP 调用延迟（客户端端到端毫秒）；simulate 并发 2 线程，稳定节流 0.12s；replay 串行 3 次",
        "summary": {
            "simulate": sim_stats,
            "simulateInternalMs": stats_of(sim_internal),
            "replay": replay_stats,
            "errors": sim_errors + replay_err_n,
            "defects": sim_defects + replay_defects,
        },
    }
    dump("D1-14-01", "e_perf.json", e_perf)

    resolved = eval_passed and perf_passed
    apply_summary(e_eval, e_perf, resolved)
    print("[D1-14-01] eval=%s perf=%s assertions=%s" % (
        "PASS" if eval_passed else "FAIL", "PASS" if perf_passed else "FAIL",
        json.dumps(assertions, ensure_ascii=False)))
    print("[D1-14-01] evalSummary=%s" % json.dumps(eval_summary, ensure_ascii=False))
    print("[D1-14-01] perfSummary=%s" % json.dumps(e_perf["summary"], ensure_ascii=False))
    return 0 if resolved else 1


def as_float_safe(x):
    try:
        return float(str(x))
    except (TypeError, ValueError):
        return None


if __name__ == "__main__":
    raise SystemExit(main())
