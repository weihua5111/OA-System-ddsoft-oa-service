#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-12-03 真实运行层取证：AiCompat 存量 AI 能力兼容路由与内核真实委派（E-E2E）。

全部真实 HTTP + psql 回读，不使用任何静态字面量：
  1) GET /ai-compat/features 与 /ai-compat/regression：14 个存量 feature 的映射/权限/内核路由核对；
  2) 真实准备：Outbox 事件（供 open.api.call 真实消费）、PROMPT/SKILL 评测套件与草稿；
  3) 14 个 feature 逐个 POST /ai-compat/route execute=true 走 Action 网关真实委派内核动作；
     eval 用例走 eval.case.run 真实运行 EvalOps 套件，随后用真实 runId 提交评测→审批→100% 灰度，
     再用 prompt/skill feature 委派 prompt.resolve / skill.resolve；
  4) 负向探针：未知 feature 拒绝、ghost eventId 拒绝、默认（不传 execute）仅 DRY_RUN；
  5) 安全探针：无 token / 错 token 调用必须 401；
  6) psql 回读 sys_action_invocation（trace_id == correlationId）、sys_event_consume_log、
     sys_prompt_skill、sys_eval_run、sys_ops_action_event；
  7) 写出 e_e2e / e_trace / e_sec / e_parity / live_compat_delegate。
"""
from __future__ import annotations

import datetime
import json
import os
import re
import shutil
import socket
import subprocess
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EVIDENCE = ROOT / "evidence" / "D1-12-03"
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

PROMPT_CODE = "aicompat-prompt-%s" % RUN_ID
SKILL_CODE = "aicompat-skill-%s" % RUN_ID
PROMPT_SUITE = "aicompat-suite-prompt-%s" % RUN_ID
SKILL_SUITE = "aicompat-suite-skill-%s" % RUN_ID
VERSION = "1.0.0"
PROBE_CONSUMER = "ai-compat-probe"

# feature → 该 action 契约要求的真实入参（键名与 spec/schema/action/<action>.input.json 一致）
FEATURES = {
    "agent": {"goal": "汇总本周协作任务进展（AiCompat 委派实测 %s）" % RUN_ID},
    "assistant": {"goal": "回答：本周有哪些待办（AiCompat 委派实测 %s）" % RUN_ID},
    "automation": {"goal": "每日待办提醒（AiCompat 委派实测 %s）" % RUN_ID},
    "capability": {},
    "knowledge": {"query": "协作任务", "limit": 5},
    "model": {"capability": "chat"},
    "open": {},        # eventId 由准备阶段真实发布后回填
    "ops": {},
    "personal": {},
    "prompt": {"code": PROMPT_CODE},
    "skill": {"code": SKILL_CODE},
    "workflow": {"goal": "AI 步骤：生成任务摘要（AiCompat 委派实测 %s）" % RUN_ID},
    "eval": {"code": PROMPT_SUITE},
    "workai": {},
}
PROBE_ORDER = ["agent", "assistant", "automation", "capability", "knowledge", "model",
               "open", "ops", "personal", "workflow", "workai", "eval", "prompt", "skill"]


def now() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def wait_port(timeout_s: int = 120) -> bool:
    deadline = time.time() + timeout_s
    while time.time() < deadline:
        try:
            with socket.create_connection(("127.0.0.1", 8083), timeout=2):
                return True
        except OSError:
            time.sleep(2.0)
    return False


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
    last = None
    for _ in range(8):
        try:
            req = urllib.request.Request(BASE + "/auth/login", data=LOGIN_BODY,
                                         headers={"Content-Type": "application/json"}, method="POST")
            with urllib.request.urlopen(req, timeout=20) as r:
                j = json.loads(r.read().decode("utf-8"))
            tok = (j.get("data") or {}).get("access_token") or (j.get("data") or {}).get("token")
            return j, tok
        except urllib.error.HTTPError as e:
            last = e
            if e.code == 429:
                time.sleep(1.0)
                continue
            raise
        except Exception as e:  # noqa: BLE001
            last = e
            time.sleep(2.0)
    return {"_login_error": str(last)}, None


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


def trim_result(res):
    if res is None:
        return None
    if not isinstance(res, dict):
        s = json.dumps(res, ensure_ascii=False)
        return res if len(s) <= 800 else s[:800] + "...<truncated>"
    out = {}
    for k, v in res.items():
        s = json.dumps(v, ensure_ascii=False)
        if len(s) > 800:
            out[k] = {"_type": type(v).__name__, "_len": len(v) if hasattr(v, "__len__") else None,
                      "_preview": s[:350]}
        else:
            out[k] = v
    return out


def route(feature: str, args: dict, token: str, label: str | None = None, execute: bool = True) -> dict:
    cid = "probe-compat-%s-%s" % (RUN_ID, label or feature)
    body = {"feature": feature, "correlationId": cid}
    if execute:
        body["execute"] = True
    body.update(args)
    resp = http("POST", "/ai-compat/route", body, token)
    d = resp.get("data") if isinstance(resp.get("data"), dict) else {}
    gw = d.get("delegateResult") if isinstance(d.get("delegateResult"), dict) else {}
    res = gw.get("result") if isinstance(gw.get("result"), dict) else None
    return {
        "feature": feature,
        "label": label or feature,
        "args": args,
        "execute": execute,
        "correlationId": cid,
        "correlationIdEcho": d.get("correlationId"),
        "kernelAvailable": d.get("kernelAvailable"),
        "delegate": d.get("delegate"),
        "executeRequested": d.get("executeRequested"),
        "delegateDryRun": d.get("delegateDryRun"),
        "delegated": d.get("delegated"),
        "delegateStatus": d.get("delegateStatus"),
        "delegateRejectCode": d.get("delegateRejectCode"),
        "delegateRejectMessage": d.get("delegateRejectMessage"),
        "delegateGatewayStatus": d.get("delegateGatewayStatus"),
        "gatewayStatus": gw.get("status"),
        "gatewayCode": gw.get("code"),
        "gatewayMessage": gw.get("message"),
        "gatewayAction": gw.get("action"),
        "gatewayVersion": gw.get("version"),
        "invocationId": gw.get("invocationId"),
        "legacyPageIntact": d.get("legacyPageIntact"),
        "legacyPageIntactStatus": d.get("legacyPageIntactStatus"),
        "result": trim_result(res),
        "resultRaw": res,
        "http": resp["http"],
        "apiCode": resp["code"],
        "apiMsg": resp["msg"],
        "ms": resp["ms"],
        "error": None if resp["http"] == 200 else resp["msg"],
    }


def record_public(r: dict) -> dict:
    out = {k: v for k, v in r.items() if k != "resultRaw"}
    return out


def promote(token: str, kind: str, code: str, run_id) -> list:
    steps = []
    r = http("POST", "/prompt-skills/%s/%s/eval" % (code, VERSION), {"evalRunId": run_id}, token)
    d = r.get("data") if isinstance(r.get("data"), dict) else {}
    steps.append({"step": "submit-eval:%s" % code, "request": "POST /prompt-skills/{code}/{version}/eval",
                  "response": slim(r)})
    r2 = http("POST", "/prompt-skills/%s/%s/approve" % (code, VERSION), None, token)
    steps.append({"step": "approve:%s" % code, "request": "POST /prompt-skills/{code}/{version}/approve",
                  "response": slim(r2)})
    r3 = http("POST", "/prompt-skills/%s/%s/gray" % (code, VERSION), {"percent": 100}, token)
    steps.append({"step": "gray-100:%s" % code, "request": "POST /prompt-skills/{code}/{version}/gray {percent:100}",
                  "response": slim(r3)})
    d3 = r3.get("data") if isinstance(r3.get("data"), dict) else {}
    return steps, {
        "submitOk": ok(r) and d.get("evalStatus") == "PASSED" and d.get("status") == "REVIEWED",
        "approveOk": ok(r2) and (r2.get("data") or {}).get("status") == "GRAY",
        "grayOk": ok(r3) and d3.get("status") == "ACTIVE" and str(d3.get("trafficPercent")) == "100",
    }


def main() -> int:
    global TOKEN
    EVIDENCE.mkdir(parents=True, exist_ok=True)
    started = now()
    meta = {"runId": RUN_ID, "generatedAt": now(), "startedAt": started, "base": BASE,
            "script": "scripts/ai-native/live_d11203_e2e.py"}
    steps: list[dict] = []

    if not wait_port(90):
        print("[d11203] BLOCKED: 8083 服务不可用（等待 90s 仍无法连接），未执行任何探测")
        return 2
    li, TOKEN = login()
    if not TOKEN:
        print("[d11203] BLOCKED: 登录失败: %s" % json.dumps(li, ensure_ascii=False)[:300])
        return 2

    def step(name: str, resp: dict, request: str, keep_data: bool = True) -> dict:
        steps.append({"step": name, "request": request,
                      "response": slim(resp) if keep_data else {k: resp.get(k) for k in ("http", "code", "msg", "ms")}})
        return resp

    # ---------------- 1) features & regression 静态可判定部分（真实 HTTP） ----------------
    feat_resp = http("GET", "/ai-compat/features", None, TOKEN)
    step("get_ai_compat_features", feat_resp, "GET /ai-compat/features")
    fraw = feat_resp.get("data") if isinstance(feat_resp.get("data"), list) else []
    features_view = []
    for f in fraw:
        if not isinstance(f, dict):
            continue
        features_view.append({
            "feature": f.get("feature"), "legacyController": f.get("legacyController"),
            "legacyControllerClass": f.get("legacyControllerClass"),
            "legacyRoute": f.get("legacyRoute"), "kernelEndpoint": f.get("kernelEndpoint"),
            "kernelAction": f.get("kernelAction"), "permission": f.get("permission"),
            "parity": f.get("parity"),
            "legacyClassFound": f.get("legacyClassFound"),
            "legacyBasePath": f.get("legacyBasePath"),
            "legacyRoutes": f.get("legacyRoutes"),
            "legacyPermissions": f.get("legacyPermissions"),
            "legacyBackendRoutePresent": f.get("legacyBackendRoutePresent"),
            "legacyRouteSource": f.get("legacyRouteSource"),
            "legacyRouteDeclaredMatchesResolved": f.get("legacyRouteDeclaredMatchesResolved"),
            "kernelAvailable": f.get("kernelAvailable"),
        })
    fmap = {x["feature"]: x for x in features_view}

    reg_resp = http("GET", "/ai-compat/regression", None, TOKEN)
    step("get_ai_compat_regression", reg_resp, "GET /ai-compat/regression")
    regd = reg_resp.get("data") if isinstance(reg_resp.get("data"), dict) else {}
    reg_features = []
    for f in (regd.get("features") if isinstance(regd.get("features"), list) else []):
        if not isinstance(f, dict):
            continue
        reg_features.append({
            "feature": f.get("feature"), "legacyRoute": f.get("legacyRoute"),
            "kernelEndpoint": f.get("kernelEndpoint"), "kernelAction": f.get("kernelAction"),
            "permission": f.get("permission"),
            "kernelAvailable": f.get("kernelAvailable"),
            "kernelAvailabilityReason": f.get("kernelAvailabilityReason"),
            "permissionConsistent": f.get("permissionConsistent"),
            "legacyClassFound": f.get("legacyClassFound"),
            "legacyBackendRoutePresent": f.get("legacyBackendRoutePresent"),
            "legacyRouteDeclaredMatchesResolved": f.get("legacyRouteDeclaredMatchesResolved"),
            "legacyRouteSource": f.get("legacyRouteSource"),
            "legacyRouteRetained": f.get("legacyRouteRetained"),
            "legacyRouteRetainedStatus": f.get("legacyRouteRetainedStatus"),
            "legacyRouteRetainedReason": f.get("legacyRouteRetainedReason"),
            "dataCompatible": f.get("dataCompatible"),
            "dataCompatibleStatus": f.get("dataCompatibleStatus"),
            "dataCompatibleReason": f.get("dataCompatibleReason"),
            "traceable": f.get("traceable"),
            "traceableStatus": f.get("traceableStatus"),
            "traceableReason": f.get("traceableReason"),
            "passed": f.get("passed"), "fullyVerified": f.get("fullyVerified"),
            "fullyVerifiedReason": f.get("fullyVerifiedReason"), "reason": f.get("reason"),
        })

    # ---------------- 2) 准备真实被探测对象 ----------------
    ev_resp = http("POST", "/events/backbone/publish", {
        "eventType": "AiCompatDelegateProbe", "version": "1.0.0",
        "aggregateType": "AiCompatProbe", "aggregateId": RUN_ID,
        "payload": {"runId": RUN_ID, "note": "D1-12-03 委派实测"},
        "correlationId": "probe-compat-%s-open" % RUN_ID,
    }, TOKEN)
    step("publish_outbox_event", ev_resp, "POST /events/backbone/publish")
    event_id = (ev_resp.get("data") or {}).get("eventId") if isinstance(ev_resp.get("data"), dict) else None
    if event_id:
        FEATURES["open"] = {"consumer": PROBE_CONSUMER, "eventId": str(event_id)}

    for kind, code, suite in (("PROMPT", PROMPT_CODE, PROMPT_SUITE), ("SKILL", SKILL_CODE, SKILL_SUITE)):
        rs = http("POST", "/evalops/suites", {
            "code": suite, "name": "AiCompat 委派实测套件 %s" % suite,
            "targetType": kind, "targetVersion": VERSION, "threshold": 1.0,
            # 用例自带 actual：EvalOps 仍真实执行套件与评分并落库，但不调用模型，证据中如实标注 supplied_actual
            "cases": [{"id": "case-1", "input": "1+1=?", "expected": "2", "actual": "2", "match": "equals"}],
        }, TOKEN)
        step("register_suite:%s" % suite, rs, "POST /evalops/suites")
        rp = http("POST", "/prompt-skills", {
            "code": code, "version": VERSION, "kind": kind,
            "name": "AiCompat 委派实测 %s" % code,
            "content": "你是企业 OA 助手（AiCompat 委派实测 %s）。" % RUN_ID,
            "evalSuite": suite,
        }, TOKEN)
        step("register_%s:%s" % (kind.lower(), code), rp, "POST /prompt-skills")

    # ---------------- 3) 14 个 feature 逐个真实委派 ----------------
    results: list[dict] = []
    extra_probes: list[dict] = []
    promote_steps: list[dict] = []
    promote_ok: dict[str, dict] = {}
    eval_prompt_run_id = None
    eval_skill_run_id = None

    for feature in PROBE_ORDER:
        r = route(feature, FEATURES[feature], TOKEN)
        results.append(r)
        if feature == "eval":
            raw = r.get("resultRaw") if isinstance(r.get("resultRaw"), dict) else {}
            eval_prompt_run_id = raw.get("runId")
        if feature == "eval":
            # eval 再跑 SKILL 套件（同一 feature 的第二条真实委派探针）
            r2 = route("eval", {"code": SKILL_SUITE}, TOKEN, label="eval-skill")
            extra_probes.append(r2)
            raw2 = r2.get("resultRaw") if isinstance(r2.get("resultRaw"), dict) else {}
            eval_skill_run_id = raw2.get("runId")
            # 用真实 runId 提交评测→审批→100% 灰度，使 prompt/skill resolve 有已发布版本
            ps, pok = promote(TOKEN, "PROMPT", PROMPT_CODE, eval_prompt_run_id)
            promote_steps += ps
            promote_ok["prompt"] = pok
            ps2, pok2 = promote(TOKEN, "SKILL", SKILL_CODE, eval_skill_run_id)
            promote_steps += ps2
            promote_ok["skill"] = pok2

    # ---------------- 4) 负向探针 ----------------
    ghost = route("open", {"consumer": PROBE_CONSUMER, "eventId": "ghost-event-%s" % RUN_ID},
                  TOKEN, label="open-ghost")
    dryrun_cid = "probe-compat-%s-agent-dryrun" % RUN_ID
    dry_resp = http("POST", "/ai-compat/route", {
        "feature": "agent", "correlationId": dryrun_cid,
        "goal": "默认 dry-run 探针（AiCompat %s）" % RUN_ID,
    }, TOKEN)
    step("default_dry_run_probe", dry_resp, "POST /ai-compat/route (no execute)")
    dryd = dry_resp.get("data") if isinstance(dry_resp.get("data"), dict) else {}
    dry_gw = dryd.get("delegateResult") if isinstance(dryd.get("delegateResult"), dict) else {}

    unknown_cid = "probe-compat-%s-unknown" % RUN_ID
    unknown_resp = http("POST", "/ai-compat/route", {
        "feature": "d11203-unknown-%s" % RUN_ID, "correlationId": unknown_cid, "execute": True,
    }, TOKEN)
    step("unknown_feature_probe", unknown_resp, "POST /ai-compat/route unknown feature")

    # ---------------- 5) 安全探针（无 token / 错 token） ----------------
    unauth_features = http("GET", "/ai-compat/features", None, None)
    unauth_route = http("POST", "/ai-compat/route", {
        "feature": "agent", "correlationId": "probe-compat-%s-unauth-route" % RUN_ID,
        "execute": True, "goal": "未鉴权探针",
    }, None)
    bad_route = http("POST", "/ai-compat/route", {
        "feature": "agent", "correlationId": "probe-compat-%s-badtoken-route" % RUN_ID,
        "execute": True, "goal": "错误令牌探针",
    }, "invalid-token-%s" % RUN_ID)
    bad_regression = http("GET", "/ai-compat/regression", None, "invalid-token-%s" % RUN_ID)
    for nm, rr, req in (
        ("unauth_get_features", unauth_features, "GET /ai-compat/features (no token)"),
        ("unauth_post_route", unauth_route, "POST /ai-compat/route (no token)"),
        ("badtoken_post_route", bad_route, "POST /ai-compat/route (invalid token)"),
        ("badtoken_get_regression", bad_regression, "GET /ai-compat/regression (invalid token)"),
    ):
        steps.append({"step": nm, "request": req,
                      "response": {k: rr.get(k) for k in ("http", "code", "msg", "ms")}})

    # ---------------- 6) psql 回读 ----------------
    like = "probe-compat-%s%%" % RUN_ID
    inv_rows = psql_json(
        "select coalesce(json_agg(t order by t.invocation_id), '[]'::json) from ("
        "select invocation_id, request_key, action_code, version, risk, caller, agent_allowed, status, "
        "error_message, trace_id, duration_ms, to_char(created_at,'YYYY-MM-DD HH24:MI:SS') as created_at "
        "from sys_action_invocation where tenant_id='000000' and request_key like '" + like + "' "
        "order by invocation_id) t")
    consume_rows = psql_json(
        "select coalesce(json_agg(t order by t.consume_id), '[]'::json) from ("
        "select consume_id, consumer, event_id, to_char(consumed_at,'YYYY-MM-DD HH24:MI:SS') as consumed_at "
        "from sys_event_consume_log where tenant_id='000000' and consumer='" + PROBE_CONSUMER + "' "
        "and event_id='" + str(event_id or "") + "') t")
    skill_rows = psql_json(
        "select coalesce(json_agg(t order by t.ps_id), '[]'::json) from ("
        "select ps_id, code, name, kind, version, eval_suite, eval_status, eval_score, traffic_percent, "
        "status, approved_by, rolled_back_from, to_char(created_at,'YYYY-MM-DD HH24:MI:SS') as created_at "
        "from sys_prompt_skill where tenant_id='000000' and code in ('" + PROMPT_CODE + "','" + SKILL_CODE + "') "
        "order by ps_id) t")
    run_rows = psql_json(
        "select coalesce(json_agg(t order by t.run_id), '[]'::json) from ("
        "select run_id, suite_code, target_type, target_version, status, score, gate_passed, report_json, "
        "to_char(created_at,'YYYY-MM-DD HH24:MI:SS') as created_at "
        "from sys_eval_run where tenant_id='000000' and suite_code in ('" + PROMPT_SUITE + "','" + SKILL_SUITE + "') "
        "order by run_id) t")
    trace_rows = psql_json(
        "select coalesce(json_agg(t order by t.event_id desc), '[]'::json) from ("
        "select event_id, action, target, actor_id, result, detail, "
        "to_char(occurred_at,'YYYY-MM-DD HH24:MI:SS') as occurred_at "
        "from sys_ops_action_event where tenant_id='000000' and action='prompt.resolve' "
        "and target in ('" + PROMPT_CODE + "','" + SKILL_CODE + "') order by event_id desc limit 20) t")

    irows = inv_rows.get("rows") if isinstance(inv_rows.get("rows"), list) else []
    crows = consume_rows.get("rows") if isinstance(consume_rows.get("rows"), list) else []
    srows = skill_rows.get("rows") if isinstance(skill_rows.get("rows"), list) else []
    rrows = run_rows.get("rows") if isinstance(run_rows.get("rows"), list) else []
    trows = trace_rows.get("rows") if isinstance(trace_rows.get("rows"), list) else []
    inv_map = {str(x.get("request_key")): x for x in irows if isinstance(x, dict)}
    smap = {(str(x.get("code")), str(x.get("version"))): x for x in srows if isinstance(x, dict)}
    db_ok = bool(inv_rows.get("ok") and consume_rows.get("ok") and skill_rows.get("ok")
                 and run_rows.get("ok") and trace_rows.get("ok"))

    # ---------------- 7) 断言 ----------------
    main_rows = [r for r in results if r["feature"] != "eval" or str((r.get("args") or {}).get("code")) == PROMPT_SUITE]
    executed = [r for r in main_rows if r["delegateStatus"] == "EXECUTED"]
    rejected_main = [r for r in main_rows if r["delegateStatus"] == "REJECTED"]
    other_main = [r for r in main_rows if r["delegateStatus"] not in ("EXECUTED", "REJECTED")]

    trace_checks = []
    for r in main_rows:
        cid = r["correlationId"]
        db_row = inv_map.get(cid) or {}
        expected_action = (fmap.get(r["feature"]) or {}).get("kernelAction")
        trace_checks.append({
            "feature": r["feature"],
            "correlationId": cid,
            "responseCorrelationId": r.get("correlationIdEcho"),
            "responseMatched": r.get("correlationIdEcho") == cid,
            "delegateStatus": r.get("delegateStatus"),
            "gatewayStatus": r.get("gatewayStatus"),
            "invocationId": r.get("invocationId"),
            "expectedAction": expected_action,
            "dbRequestKey": db_row.get("request_key"),
            "dbActionCode": db_row.get("action_code"),
            "dbStatus": db_row.get("status"),
            "dbTraceId": db_row.get("trace_id"),
            "dbTraceMatched": db_row.get("trace_id") == cid,
            "dbActionMatched": db_row.get("action_code") == expected_action,
        })
    ghost_row = inv_map.get(ghost["correlationId"]) or {}
    dry_row = inv_map.get(dryrun_cid) or {}
    eval_skill_row = inv_map.get("probe-compat-%s-eval-skill" % RUN_ID) or {}

    e2e_assertions = {
        "features_endpoint_returns_14": bool(ok(feat_resp) and len(features_view) == 14),
        "features_all_legacy_backend_route_present": bool(features_view and all(
            x.get("legacyClassFound") is True and x.get("legacyBackendRoutePresent") is True
            and x.get("legacyRouteDeclaredMatchesResolved") is True for x in features_view)),
        # /ai-compat/features 只返回反射核对结果，不带 kernelAvailable；该字段在 /regression 逐 feature 返回
        "regression_all_kernel_available_14": bool(
            len(reg_features) == 14 and all(x.get("kernelAvailable") is True for x in reg_features)),
        "regression_static_verified_14": bool(
            ok(reg_resp) and int(str(regd.get("total") or 0)) == 14
            and int(str(regd.get("passed") or 0)) == 14 and int(str(regd.get("failed") or 0)) == 0
            and regd.get("verificationStatus") == "STATIC_VERIFIED"
            and len(reg_features) == 14
            and all(x.get("kernelAvailable") is True and x.get("permissionConsistent") is True for x in reg_features)),
        "regression_parity_honestly_unknown": bool(
            regd.get("parity") is False and regd.get("parityStatus") == "UNKNOWN"
            and all(x.get("dataCompatible") is False and x.get("legacyRouteRetained") is False
                    and x.get("traceable") is False for x in reg_features)),
        "outbox_event_published": bool(ok(ev_resp) and event_id),
        "all_14_features_executed_via_route": bool(
            len(main_rows) == 14 and len(executed) == 14 and not rejected_main and not other_main
            and all(r["delegated"] is True and r["gatewayStatus"] == "SUCCESS" for r in main_rows)),
        "eval_prompt_suite_executed_via_route": bool(
            eval_prompt_run_id is not None
            and (results[[x["feature"] for x in results].index("eval")].get("delegateStatus") == "EXECUTED")
            and str(((results[[x["feature"] for x in results].index("eval")].get("resultRaw") or {}).get("gatePassed"))).lower() == "true"),
        "eval_skill_suite_executed_via_route": bool(
            eval_skill_run_id is not None and extra_probes
            and extra_probes[0].get("delegateStatus") == "EXECUTED"
            and str((extra_probes[0].get("resultRaw") or {}).get("gatePassed")).lower() == "true"),
        "prompt_promoted_and_resolved": bool(
            promote_ok.get("prompt", {}).get("submitOk") and promote_ok.get("prompt", {}).get("approveOk")
            and promote_ok.get("prompt", {}).get("grayOk")
            and (results[[x["feature"] for x in results].index("prompt")].get("delegateStatus") == "EXECUTED")
            and str(((results[[x["feature"] for x in results].index("prompt")].get("resultRaw") or {}).get("version"))) == VERSION
            and str(((results[[x["feature"] for x in results].index("prompt")].get("resultRaw") or {}).get("source"))) == "ACTIVE"),
        "skill_promoted_and_resolved": bool(
            promote_ok.get("skill", {}).get("submitOk") and promote_ok.get("skill", {}).get("approveOk")
            and promote_ok.get("skill", {}).get("grayOk")
            and (results[[x["feature"] for x in results].index("skill")].get("delegateStatus") == "EXECUTED")
            and str(((results[[x["feature"] for x in results].index("skill")].get("resultRaw") or {}).get("version"))) == VERSION
            and str(((results[[x["feature"] for x in results].index("skill")].get("resultRaw") or {}).get("source"))) == "ACTIVE"),
        "unknown_feature_rejected": bool(
            rejected(unknown_resp) and has_msg(unknown_resp, "AI_COMPAT_FEATURE_UNKNOWN")),
        "ghost_event_rejected": bool(
            ghost["delegateStatus"] == "REJECTED"
            and "EVENT_NOT_FOUND" in str(ghost.get("delegateRejectMessage") or "")),
        "default_dry_run_not_executed": bool(
            ok(dry_resp) and dryd.get("delegateDryRun") is True and dryd.get("delegated") is False
            and dryd.get("delegateStatus") == "DRY_RUN" and dry_gw.get("status") == "DRY_RUN"
            and dry_row == {}),
        "no_unauth_access": bool(
            rejected(unauth_features) and rejected(unauth_route)
            and rejected(bad_route) and rejected(bad_regression)
            and all(int(str(x.get("http") or 0)) == 401 or int(str(x.get("code") or 0)) == 401
                    for x in (unauth_features, unauth_route, bad_route, bad_regression))),
        "db_invocations_persisted_14_success": bool(
            db_ok and all((inv_map.get(r["correlationId"]) or {}).get("status") == "SUCCESS" for r in main_rows)),
        "db_trace_id_matches_correlation_id": bool(
            db_ok and all(t["dbTraceMatched"] and t["dbActionMatched"] for t in trace_checks)),
        "db_ghost_failed_invocation_recorded": bool(
            db_ok and ghost_row.get("status") == "FAILED"
            and "EVENT_NOT_FOUND" in str(ghost_row.get("error_message") or "")
            and ghost_row.get("trace_id") == ghost["correlationId"]),
        "db_eval_skill_invocation_recorded": bool(
            db_ok and eval_skill_row.get("status") == "SUCCESS"
            and eval_skill_row.get("action_code") == "eval.case.run"
            and eval_skill_row.get("trace_id") == "probe-compat-%s-eval-skill" % RUN_ID),
        "db_event_consume_row_persisted": bool(db_ok and len(crows) == 1 and str(crows[0].get("event_id")) == str(event_id)),
        "db_prompt_skill_active": bool(
            db_ok and (smap.get((PROMPT_CODE, VERSION)) or {}).get("status") == "ACTIVE"
            and str((smap.get((PROMPT_CODE, VERSION)) or {}).get("traffic_percent")) == "100"
            and (smap.get((PROMPT_CODE, VERSION)) or {}).get("eval_status") == "PASSED"
            and (smap.get((SKILL_CODE, VERSION)) or {}).get("status") == "ACTIVE"
            and str((smap.get((SKILL_CODE, VERSION)) or {}).get("traffic_percent")) == "100"
            and (smap.get((SKILL_CODE, VERSION)) or {}).get("eval_status") == "PASSED"),
        "db_eval_runs_persisted": bool(
            db_ok and len(rrows) >= 2
            and all(x.get("status") == "PASSED" and x.get("gate_passed") is True for x in rrows)
            and all("supplied_actual_only" in str(x.get("report_json") or "") for x in rrows)),
        "db_resolve_trace_events_persisted": bool(db_ok and len(trows) >= 2),
    }

    sec_assertions = {
        "unauth_features_rejected": rejected(unauth_features),
        "unauth_route_rejected": rejected(unauth_route),
        "badtoken_route_rejected": rejected(bad_route),
        "badtoken_regression_rejected": rejected(bad_regression),
        "all_security_probes_401": all(
            int(str(x.get("http") or 0)) == 401 or int(str(x.get("code") or 0)) == 401
            for x in (unauth_features, unauth_route, bad_route, bad_regression)),
        "unknown_feature_rejected": rejected(unknown_resp) and has_msg(unknown_resp, "AI_COMPAT_FEATURE_UNKNOWN"),
        "ghost_event_rejected": ghost["delegateStatus"] == "REJECTED"
                                and "EVENT_NOT_FOUND" in str(ghost.get("delegateRejectMessage") or ""),
        "permissions_consistent_all_14": bool(
            len(reg_features) == 14 and all(x.get("permissionConsistent") is True for x in reg_features)),
        "legacy_permissions_annotated_at_least_11": bool(
            features_view and sum(1 for x in features_view if x.get("legacyPermissions")) >= 11),
    }

    trace_assertions = {
        "response_correlation_id_echoed_all_14": bool(
            len(trace_checks) == 14 and all(t["responseMatched"] for t in trace_checks)),
        "db_trace_id_equals_correlation_id_all_14": bool(
            db_ok and all(t["dbTraceMatched"] for t in trace_checks)),
        "db_action_matches_feature_mapping_all_14": bool(
            db_ok and all(t["dbActionMatched"] and t["dbStatus"] == "SUCCESS" for t in trace_checks)),
        "eval_skill_invocation_trace_recorded": bool(
            db_ok and eval_skill_row.get("status") == "SUCCESS" and eval_skill_row.get("trace_id") == "probe-compat-%s-eval-skill" % RUN_ID),
        "ghost_invocation_trace_failed_recorded": bool(
            db_ok and ghost_row.get("status") == "FAILED" and ghost_row.get("trace_id") == ghost["correlationId"]),
        "event_consume_log_persisted": bool(
            db_ok and len(crows) == 1 and str(crows[0].get("event_id")) == str(event_id)),
        "resolve_ops_events_persisted": bool(db_ok and len(trows) >= 2),
    }

    e2e_status = "passed" if all(e2e_assertions.values()) else "failed"
    sec_status = "passed" if all(sec_assertions.values()) else "failed"
    trace_status = "passed" if all(trace_assertions.values()) else "failed"

    parity_static_ok = e2e_assertions["regression_static_verified_14"]
    parity_honest = e2e_assertions["regression_parity_honestly_unknown"]
    parity_status = "static_verified_parity_unknown" if parity_static_ok and parity_honest else "failed"

    public_results = [record_public(r) for r in results]
    public_extra = [record_public(r) for r in extra_probes]

    req_summary = {"totalHttpCalls": len(HTTP_LOG),
                   "httpErrors": sum(1 for x in HTTP_LOG if x["http"] != 200),
                   "rateLimited429Retries": sum(int(x.get("retry429") or 0) for x in HTTP_LOG)}

    e_e2e = {
        "task": "D1-12-03",
        "check": "E-E2E AiCompat 存量 AI 能力兼容路由与内核真实委派",
        "status": e2e_status,
        "executionKind": "live_http_e2e",
        "httpE2e": True,
        "dbE2e": bool(db_ok),
        "browserE2e": False,
        **meta,
        "promptCode": PROMPT_CODE,
        "skillCode": SKILL_CODE,
        "evalSuites": {"prompt": PROMPT_SUITE, "skill": SKILL_SUITE},
        "evalRunIds": {"prompt": str(eval_prompt_run_id) if eval_prompt_run_id is not None else None,
                       "skill": str(eval_skill_run_id) if eval_skill_run_id is not None else None},
        "outboxEventId": event_id,
        "features": features_view,
        "regression": {
            "total": regd.get("total"), "passed": regd.get("passed"), "failed": regd.get("failed"),
            "unknown": regd.get("unknown"), "parity": regd.get("parity"),
            "parityStatus": regd.get("parityStatus"), "parityReason": regd.get("parityReason"),
            "verificationStatus": regd.get("verificationStatus"),
            "verificationNote": regd.get("verificationNote"), "security": regd.get("security"),
            "features": reg_features,
        },
        "preparationSteps": steps,
        "promotionSteps": promote_steps,
        "delegationResults": public_results,
        "extraProbes": public_extra,
        "negativeProbes": {
            "unknownFeature": {k: unknown_resp.get(k) for k in ("http", "code", "msg", "ms")},
            "ghostEvent": record_public(ghost),
            "defaultDryRun": {
                "request": "POST /ai-compat/route (execute 未传)",
                "correlationId": dryrun_cid,
                "http": dry_resp.get("http"), "code": dry_resp.get("code"), "msg": dry_resp.get("msg"),
                "delegateDryRun": dryd.get("delegateDryRun"), "delegated": dryd.get("delegated"),
                "delegateStatus": dryd.get("delegateStatus"), "gatewayStatus": dry_gw.get("status"),
                "sideEffects": dry_gw.get("sideEffects"), "idempotencyRecorded": dry_gw.get("idempotencyRecorded"),
                "dbInvocationRow": dry_row or None,
            },
        },
        "delegationSummary": {
            "total": len(main_rows), "executed": len(executed),
            "rejected": len(rejected_main), "other": len(other_main),
            "executedFeatures": [r["feature"] for r in executed],
        },
        "assertions": e2e_assertions,
        "dbReadback": {
            "sys_action_invocation": inv_rows,
            "sys_event_consume_log": consume_rows,
            "sys_prompt_skill": skill_rows,
            "sys_eval_run": run_rows,
            "sys_ops_action_event": trace_rows,
        },
        "requestSummary": req_summary,
        "measurement": "真实 HTTP 调用 8083：/ai-compat/features 与 /ai-compat/regression（14 feature 反射映射与内核路由/权限核对）；"
                       "/events/backbone/publish 真实发布 Outbox 事件；/evalops/suites 与 /prompt-skills 真实创建被探测对象；"
                       "14 个 feature 逐个 POST /ai-compat/route execute=true 经 Action 网关真实委派内核动作并执行；"
                       "eval 通过 eval.case.run 真实运行 EvalOps 套件（用例自带 actual，supplied_actual_only），"
                       "再用真实 runId 提交评测→审批→100% 灰度，prompt/skill 委派 resolve；"
                       "psql 回读 sys_action_invocation / sys_event_consume_log / sys_prompt_skill / sys_eval_run / sys_ops_action_event",
        "notCovered": [
            "浏览器/前端页面未纳入本卡 E2E（browserE2e=false），legacyPageIntact 按后端 fail-closed 仍为 false/UNKNOWN",
            "未用非超管账号做权限拒绝实测（仅验证无/错 token 401 与 feature 权限声明一致性）",
            "eval 套件用例自带 actual（supplied_actual_only），未在本卡触发真实模型调用（模型评测已在 D1-12-02 取证）",
            "legacy 页面路由保留与历史数据兼容性无真实回归数据源，e_parity 如实保留 false/UNKNOWN",
        ],
        "knownDefects": [
            "sys_action_definition 表为空，Action 契约由 spec/actions 文件加载；显式按版本号解析会返回 ACTION_VERSION_NOT_FOUND（本次委派版本均走默认 ACTIVE/spec 解析）",
            "AiCompat /regression 的 legacyRouteRetained/dataCompatible/traceable 恒为 false/UNKNOWN（后端未能/未执行页面、数据与链路回归），不可据此宣称整体 parity 通过",
        ],
    }

    e_trace = {
        "task": "D1-12-03",
        "check": "E-TRACE AiCompat correlationId 传播与内核调用/Outbox 追踪",
        "status": trace_status,
        "executionKind": "live_http_e2e",
        "httpE2e": True,
        "dbE2e": bool(db_ok),
        "browserE2e": False,
        **meta,
        "delegate": "kernel",
        "endpoint": "POST /ai-compat/route",
        "correlationIdPropagated": bool(all(t["responseMatched"] and t["dbTraceMatched"] for t in trace_checks))
                                   and len(trace_checks) == 14,
        "tracePath": "response.correlationId → ActionGateway requestKey(=correlationId) → sys_action_invocation.trace_id(=requestKey); "
                     "open.api.call 另落 sys_event_consume_log；prompt/skill resolve 另落 sys_ops_action_event",
        "features": trace_checks,
        "negativeProbeTrace": {
            "ghostEvent": {"correlationId": ghost["correlationId"], "delegateStatus": ghost["delegateStatus"],
                           "delegateRejectMessage": ghost.get("delegateRejectMessage"), "dbInvocation": ghost_row or None},
            "evalSkillProbe": {"correlationId": "probe-compat-%s-eval-skill" % RUN_ID,
                               "delegateStatus": extra_probes[0].get("delegateStatus") if extra_probes else None,
                               "dbInvocation": eval_skill_row or None},
        },
        "dbReadback": {
            "sys_action_invocation": inv_rows,
            "sys_event_consume_log": consume_rows,
            "sys_ops_action_event": trace_rows,
        },
        "assertions": trace_assertions,
        "measurement": "逐个 feature 记录请求 correlationId、响应 correlationId 回显、Action 网关 invocationId，"
                       "并以 psql 回读 sys_action_invocation.trace_id / request_key 与响应 correlationId 逐条比对；"
                       "open.api.call 真实消费 Outbox 事件后在 sys_event_consume_log 回读；prompt/skill resolve 在 sys_ops_action_event 回读",
        "notCovered": [
            "未验证跨服务/跨线程 MDC traceId 透传到日志系统（仅业务库表 trace_id/request_key 链路）",
        ],
    }

    e_sec = {
        "task": "D1-12-03",
        "check": "E-SEC AiCompat 鉴权边界与内核权限一致性",
        "status": sec_status,
        "executionKind": "live_http_e2e",
        "httpE2e": True,
        "dbE2e": bool(db_ok),
        "browserE2e": False,
        **meta,
        "securityProbes": [
            {"name": "unauth_get_features", "request": "GET /ai-compat/features (no token)",
             "response": {k: unauth_features.get(k) for k in ("http", "code", "msg", "ms")}},
            {"name": "unauth_post_route_execute", "request": "POST /ai-compat/route execute=true (no token)",
             "response": {k: unauth_route.get(k) for k in ("http", "code", "msg", "ms")}},
            {"name": "badtoken_post_route_execute", "request": "POST /ai-compat/route execute=true (invalid token)",
             "response": {k: bad_route.get(k) for k in ("http", "code", "msg", "ms")}},
            {"name": "badtoken_get_regression", "request": "GET /ai-compat/regression (invalid token)",
             "response": {k: bad_regression.get(k) for k in ("http", "code", "msg", "ms")}},
            {"name": "unknown_feature", "request": "POST /ai-compat/route unknown feature (admin token)",
             "response": {k: unknown_resp.get(k) for k in ("http", "code", "msg", "ms")}},
            {"name": "ghost_event", "request": "POST /ai-compat/route open.api.call ghost eventId (admin token)",
             "response": {"http": ghost.get("http"), "apiCode": ghost.get("apiCode"),
                          "delegateStatus": ghost.get("delegateStatus"),
                          "delegateRejectCode": ghost.get("delegateRejectCode"),
                          "delegateRejectMessage": ghost.get("delegateRejectMessage")}},
            {"name": "default_dry_run_no_side_effect", "request": "POST /ai-compat/route (execute 未传)",
             "response": {"http": dry_resp.get("http"), "code": dry_resp.get("code"),
                          "delegateDryRun": dryd.get("delegateDryRun"), "delegated": dryd.get("delegated"),
                          "delegateStatus": dryd.get("delegateStatus"), "gatewayStatus": dry_gw.get("status"),
                          "dbInvocationRow": dry_row or None}},
        ],
        "legacyPermissions": [
            {"feature": x.get("feature"), "legacyController": x.get("legacyController"),
             "legacyPermissions": x.get("legacyPermissions"), "permission": x.get("permission"),
             "kernelEndpoint": x.get("kernelEndpoint"), "kernelAction": x.get("kernelAction")}
            for x in features_view
        ],
        "regressionPermissionChecks": [
            {"feature": x.get("feature"), "permission": x.get("permission"),
             "permissionConsistent": x.get("permissionConsistent"),
             "kernelAvailable": x.get("kernelAvailable")}
            for x in reg_features
        ],
        "legacyPermissionSummary": {
            "annotatedCount": sum(1 for x in features_view if x.get("legacyPermissions")),
            "emptyAnnotationFeatures": [x.get("feature") for x in features_view if not x.get("legacyPermissions")],
            "note": "legacyPermissions 来自反射读取存量 Controller 方法级 @SaCheckPermission；"
                    "assistant/open/workai 三个存量 Controller 未反射到方法级权限注解（非本轮改动，如实记录）",
        },
        "assertions": sec_assertions,
        "measurement": "真实 HTTP 探针：无 token / 错误 token 访问 /ai-compat/features、/ai-compat/route(execute=true)、"
                       "/ai-compat/regression 均须 401；未知 feature 拒绝 AI_COMPAT_FEATURE_UNKNOWN；"
                       "ghost event 拒绝 EVENT_NOT_FOUND；默认 dry-run 不产生调用记录；"
                       "/ai-compat/regression 逐个 feature 核对 permissionConsistent；/ai-compat/features 反射核对 legacyPermissions",
        "notCovered": [
            "未用非超管账号做 execute=true 的权限拒绝实测（服务层 require('system:config:edit') 仅做代码核对与超管正向验证）",
            "assistant/open/workai 三个存量 Controller 未反射到方法级 @SaCheckPermission 注解，其存量权限边界未在本轮实测",
        ],
    }

    e_parity = {
        "task": "D1-12-03",
        "check": "E-PARITY AiCompat 14 feature 兼容映射与权限一致性",
        "status": "partial",
        "executionKind": "live_http_e2e",
        "httpE2e": True,
        "dbE2e": bool(db_ok),
        "browserE2e": False,
        **meta,
        "statusMeaning": "后端静态可判定维度真实核对通过（14/14 kernelAvailable && permissionConsistent）；"
                         "legacy 页面/数据兼容性未执行真实回归，后端 fail-closed 标 false/UNKNOWN，故整体 parity=false/UNKNOWN",
        "legacyControllersPresent": len(features_view),
        "mapped": len(features_view),
        "staticVerified": len(reg_features),
        "parity": regd.get("parity"),
        "parityStatus": regd.get("parityStatus"),
        "parityReason": regd.get("parityReason"),
        "verificationStatus": regd.get("verificationStatus"),
        "verificationNote": regd.get("verificationNote"),
        "dataCompatible": False,
        "dataCompatibleStatus": "UNKNOWN",
        "legacyRouteRetained": False,
        "legacyRouteRetainedStatus": "UNKNOWN",
        "traceable": False,
        "traceableStatus": "UNKNOWN",
        "features": reg_features,
        "assertions": {
            "features_count_14": bool(len(features_view) == 14),
            "all_legacy_controllers_found": bool(features_view and all(x.get("legacyClassFound") is True for x in features_view)),
            "all_kernel_available": bool(reg_features and all(x.get("kernelAvailable") is True for x in reg_features)),
            "all_permission_consistent": bool(reg_features and all(x.get("permissionConsistent") is True for x in reg_features)),
            "backend_parity_honestly_false_unknown": bool(
                regd.get("parity") is False and regd.get("parityStatus") == "UNKNOWN"),
        },
        "measurement": "真实调用 GET /ai-compat/features 与 GET /ai-compat/regression：14 个存量 Controller 反射核对、"
                       "kernelAvailable/permissionConsistent 静态维度逐条落证据；legacy 页面保留/数据兼容/链路追踪"
                       "后端未执行真实回归，按响应原样记录 false/UNKNOWN，不宣称整体 parity 通过",
        "notCovered": [
            "未执行前端页面回归（legacyRouteRetained=false/UNKNOWN）",
            "无历史数据兼容性回归数据源（dataCompatible=false/UNKNOWN）",
        ],
    }

    live = {
        "task": "D1-12-03",
        "check": "AiCompat 真实委派（execute=true）实测",
        "generatedAt": now(),
        "base": BASE,
        "runId": RUN_ID,
        "request": 'POST /ai-compat/route {"feature": <feature>, "correlationId": <cid>, "execute": true, <契约入参>}',
        "preparation": {
            "steps": steps,
            "note": "被探测对象均为本轮真实创建：一条 Outbox 事件、两个评测套件、一个提示词与一个技能草稿；"
                    "评测用例自带 actual（supplied_actual_only），本轮未调用任何模型，不构成真实模型评测结论。",
        },
        "promotion": {
            "steps": promote_steps,
            "note": "提示词/技能经 eval.case.run 真实运行得到 runId → submitEval(runId) → approve → gray(100) 后才具备已发布版本，"
                    "prompt.resolve / skill.resolve 因此有真实可解析对象。",
        },
        "results": public_results,
        "extraProbes": public_extra,
        "negativeProbe": {
            "unknownFeature": {k: unknown_resp.get(k) for k in ("http", "code", "msg", "ms")},
            "ghostEvent": {
                "case": "open.api.call 传入 Outbox 中不存在的 eventId",
                "result": record_public(ghost),
                "expectation": "必须 REJECTED（网关 ACTION_EXECUTION_FAILED），且拒绝原因保留内核真实错误码 EVENT_NOT_FOUND，不得返回 EXECUTED",
            },
            "defaultDryRun": {
                "correlationId": dryrun_cid,
                "delegateDryRun": dryd.get("delegateDryRun"), "delegated": dryd.get("delegated"),
                "delegateStatus": dryd.get("delegateStatus"), "gatewayStatus": dry_gw.get("status"),
                "dbInvocationRow": dry_row or None,
            },
        },
        "securityProbes": e_sec["securityProbes"],
        "dbReadback": e_e2e["dbReadback"],
        "summary": e_e2e["delegationSummary"],
        "assertions": {**e2e_assertions, **trace_assertions, **sec_assertions},
        "requestSummary": req_summary,
        "note": "EXECUTED 表示网关真实执行了内核动作；REJECTED 一律为内核如实拒绝，不构成伪成功；"
                "整体 parity 与 legacyPageIntact 保持 false/UNKNOWN（未做前端页面/数据回归）。",
    }

    files = [dump("e_e2e.json", e_e2e), dump("live_e_e2e.json", e_e2e),
             dump("e_trace.json", e_trace), dump("e_sec.json", e_sec),
             dump("e_parity.json", e_parity), dump("live_compat_delegate.json", live)]
    print("[d11203] runId=%s e2e=%s trace=%s sec=%s parity=%s"
          % (RUN_ID, e2e_status, trace_status, sec_status, parity_status))
    print("[d11203] e2e_assertions=" + json.dumps(e2e_assertions, ensure_ascii=False))
    print("[d11203] trace_assertions=" + json.dumps(trace_assertions, ensure_ascii=False))
    print("[d11203] sec_assertions=" + json.dumps(sec_assertions, ensure_ascii=False))
    print("[d11203] summary=" + json.dumps(e_e2e["delegationSummary"], ensure_ascii=False))
    print("[d11203] evalRunIds prompt=%s skill=%s eventId=%s"
          % (eval_prompt_run_id, eval_skill_run_id, event_id))
    print("[d11203] httpCalls=%d httpErrors=%d retry429=%d"
          % (req_summary["totalHttpCalls"], req_summary["httpErrors"], req_summary["rateLimited429Retries"]))
    print("[d11203] files=" + json.dumps(files, ensure_ascii=False))
    return 0 if e2e_status == "passed" and trace_status == "passed" and sec_status == "passed" else 1


if __name__ == "__main__":
    raise SystemExit(main())
