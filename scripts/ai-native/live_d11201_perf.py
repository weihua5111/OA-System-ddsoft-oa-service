#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-12-01 真实运行层取证：E-PERF（经内核模型网关真实调用的时延样本、配额、降级、路由）。

前置：
  - 本地环境文件 C:\\Users\\45113\\oa-dev-env.ps1 已注入 WORKAI_AI_BASE_URL / WORKAI_AI_API_KEY / WORKAI_AI_MODEL
    （脚本只从进程环境变量读取，证据中 baseUrl 只留主机名，绝不落密钥明文）；
  - 8083 在线服务已启动。

流程（全部真实 HTTP + psql 回读）：
  1) MODEL 评测门禁未通过时先注册真实 MODEL 套件并运行（经 probeModel 调真实模型）；
  2) 登记真实模型端点（env:// 密钥引用）并激活 ACTIVE；验证路由（chat / 敏感数据 CN / 未知能力降级）；
  3) 经 /model-gateway/invoke 连续 N 次真实调用，记录每次客户端/服务端时延、tokens、成功/失败；
  4) 配额：登记高优先级低配额端点，首次调用命中后第二次应 QUOTA_EXCEEDED 并切到下一端点；
  5) 降级：simulateFailure=true 时全部候选失败 → local-fallback 确定性降级；
  6) 用量归集：GET /model-gateway/usage 与 psql 回读 sys_model_usage 对账。
"""
from __future__ import annotations

import datetime
import json
import math
import os
import re
import shutil
import statistics
import subprocess
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EVIDENCE = ROOT / "evidence" / "D1-12-01"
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

BASE_URL = (os.environ.get("WORKAI_AI_BASE_URL") or "").strip()
API_KEY = (os.environ.get("WORKAI_AI_API_KEY") or "").strip()
MODEL = (os.environ.get("WORKAI_AI_MODEL") or "deepseek-v4.1-flash-1214").strip()
KEY_ENV = "WORKAI_AI_API_KEY"
PROMPT = "请只输出数字：1+1 等于几？"
TOKEN = None


def now() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def host_of(url: str) -> str:
    try:
        return url.split("://", 1)[-1].split("/", 1)[0]
    except Exception:  # noqa: BLE001
        return ""


HTTP_STATS = {"requests": 0, "errors": 0, "retry429": 0}


def http(method: str, path: str, body=None, token: str | None = None, timeout: float = 120.0,
         retries: int = 10) -> dict:
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    attempt = 0
    rsp = None
    HTTP_STATS["requests"] += 1
    while True:
        req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
        t0 = time.perf_counter()
        try:
            with urllib.request.urlopen(req, timeout=timeout) as r:
                j = json.loads(r.read().decode("utf-8", "replace"))
            rsp = {"http": r.status, "code": j.get("code"), "msg": j.get("msg"), "data": j.get("data"),
                   "ms": round((time.perf_counter() - t0) * 1000, 2)}
        except urllib.error.HTTPError as e:
            raw = e.read().decode("utf-8", "replace")
            try:
                j = json.loads(raw)
            except ValueError:
                j = {"_raw": raw[:200]}
            rsp = {"http": e.code, "code": j.get("code"), "msg": j.get("msg"), "data": j.get("data"),
                   "ms": round((time.perf_counter() - t0) * 1000, 2)}
        except Exception as e:  # noqa: BLE001
            rsp = {"http": 0, "code": None, "msg": "%s: %s" % (type(e).__name__, e), "data": None,
                   "ms": round((time.perf_counter() - t0) * 1000, 2)}
        if rsp.get("http") == 429 and attempt < retries:
            attempt += 1
            HTTP_STATS["retry429"] += 1
            time.sleep(1.0)
            continue
        break
    if rsp.get("http") == 0 or (rsp.get("http") or 0) >= 400:
        HTTP_STATS["errors"] += 1
    rsp["retry429"] = attempt
    return rsp


def ok(r: dict) -> bool:
    return r.get("http") == 200 and r.get("code") == 200


def pct(sorted_vals: list[float], p: float) -> float:
    if not sorted_vals:
        return 0.0
    idx = min(len(sorted_vals) - 1, max(0, int(math.ceil(p * len(sorted_vals))) - 1))
    return round(sorted_vals[idx], 3)


def stats(samples: list[float]) -> dict:
    if not samples:
        return {"count": 0, "p50": None, "p95": None, "p99": None, "min": None, "max": None, "mean": None}
    s = sorted(float(v) for v in samples if v is not None)
    return {"count": len(s), "p50": pct(s, 0.50), "p95": pct(s, 0.95), "p99": pct(s, 0.99),
            "min": round(s[0], 3), "max": round(s[-1], 3), "mean": round(statistics.fmean(s), 3)}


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
        return {"available": True, "ok": False,
                "error": (r.stderr or "").strip().replace(cfg["password"], "***")[:800]}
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


def main() -> int:
    global TOKEN
    EVIDENCE.mkdir(parents=True, exist_ok=True)
    generated = now()
    if not BASE_URL or not API_KEY:
        print("[d11201] WORKAI_AI_BASE_URL / WORKAI_AI_API_KEY 未设置，请先 . 'C:\\Users\\45113\\oa-dev-env.ps1'")
        return 2
    li = http("POST", "/auth/login", json.loads(LOGIN_BODY.decode("utf-8")))
    TOKEN = (li.get("data") or {}).get("access_token") or (li.get("data") or {}).get("token")
    if not TOKEN:
        print("[d11201] login failed")
        return 2

    ep_code = "d11201-perf-%s" % RUN_ID
    low_code = "d11201-lowquota-%s" % RUN_ID
    agent = "d11201-perf-%s" % RUN_ID
    task_id = 88000000 + int(RUN_ID[-6:])
    steps = []

    # 1) 门禁：未通过则用真实 MODEL 套件跑一次（经 probeModel 真实调用）
    gate0 = http("GET", "/evalops/gate?targetType=MODEL&targetVersion=%s" % MODEL, None, TOKEN)
    steps.append({"step": "gate_before", "response": gate0})
    gate_allowed = bool((gate0.get("data") or {}).get("allowed"))
    if not gate_allowed:
        suite_code = "d11201-model-suite-%s" % RUN_ID
        reg = http("POST", "/evalops/suites", {
            "code": suite_code, "name": "D1-12-01 模型门禁探针", "targetType": "MODEL",
            "targetVersion": MODEL, "threshold": 1.0,
            "cases": [{"id": "c1", "input": PROMPT, "expected": "2", "match": "contains"}],
        }, TOKEN)
        run = http("POST", "/evalops/suites/%s/run" % suite_code, None, TOKEN)
        steps.append({"step": "model_suite_register_and_run",
                      "register": {"http": reg.get("http"), "code": reg.get("code"), "msg": reg.get("msg")},
                      "run": run})
        gate1 = http("GET", "/evalops/gate?targetType=MODEL&targetVersion=%s" % MODEL, None, TOKEN)
        steps.append({"step": "gate_after", "response": gate1})
        gate_allowed = bool((gate1.get("data") or {}).get("allowed"))
    if not gate_allowed:
        out = {"task": "D1-12-01", "check": "E-PERF 模型网关真实调用性能/配额/降级/路由",
               "status": "failed", "generatedAt": now(), "reason": "MODEL 评测门禁未通过，无法登记 ACTIVE 端点",
               "steps": steps}
        dump("e_perf.json", out)
        print("[d11201] gate not allowed")
        return 1

    # 2) 登记主端点（真实凭据 env:// 引用）并断言 ACTIVE
    endpoint_body = {
        "code": ep_code, "provider": "aliyun-dashscope", "model": MODEL,
        "apiKeyRef": "env://" + KEY_ENV, "baseUrl": BASE_URL, "capabilities": ["chat"],
        "dataRegion": "CN", "quotaTokens": 500000, "costPer1k": 0.01, "priority": 5000,
        "status": "ACTIVE",
    }
    reg_ep = http("POST", "/model-gateway/endpoints", endpoint_body, TOKEN)
    steps.append({"step": "register_endpoint_active", "request": {k: v for k, v in endpoint_body.items()
                                                                 if k != "baseUrl"},
                  "baseUrlHost": host_of(BASE_URL), "response": reg_ep})
    ep_data = reg_ep.get("data") if isinstance(reg_ep.get("data"), dict) else {}
    endpoint_active = ok(reg_ep) and ep_data.get("status") == "ACTIVE" and ep_data.get("routable") is True

    # 3) 路由断言
    route_sensitive = http("POST", "/model-gateway/route",
                           {"capability": "chat", "sensitiveData": True}, TOKEN)
    route_unknown = http("POST", "/model-gateway/route",
                         {"capability": "embedding-unknown-%s" % RUN_ID, "sensitiveData": False}, TOKEN)
    rs = route_sensitive.get("data") or {}
    ru = route_unknown.get("data") or {}
    steps.append({"step": "route_sensitive_CN", "response": route_sensitive})
    steps.append({"step": "route_unknown_capability", "response": route_unknown})
    routing_ok = (ok(route_sensitive) and ep_code in (rs.get("candidates") or [])
                  and rs.get("degraded") is False and rs.get("requiredRegion") == "CN"
                  and ok(route_unknown) and ru.get("candidates") == [] and ru.get("degraded") is True
                  and ru.get("fallback") == "local-rules")

    # 4) 真实调用时延样本（N=8）
    n_samples = 8
    samples, t0_all = [], time.perf_counter()
    for i in range(n_samples):
        body = {"capability": "chat", "prompt": PROMPT, "agentCode": agent, "taskId": task_id,
                "maxTokens": 512, "correlationId": "d11201-%s-s%d" % (RUN_ID, i)}
        r = http("POST", "/model-gateway/invoke", body, TOKEN)
        d = r.get("data") if isinstance(r.get("data"), dict) else {}
        output = d.get("output")
        success = (ok(r) and d.get("degraded") is False and d.get("mode") == "live"
                   and isinstance(output, str) and output.strip() != "" and d.get("stub") is False)
        samples.append({
            "i": i, "http": r.get("http"), "code": r.get("code"), "msg": r.get("msg"),
            "clientMs": r.get("ms"), "serverLatencyMs": d.get("latencyMs"),
            "promptTokens": d.get("promptTokens"), "completionTokens": d.get("completionTokens"),
            "totalTokens": (int(d.get("promptTokens") or 0) + int(d.get("completionTokens") or 0)),
            "cost": d.get("cost"), "degraded": d.get("degraded"), "mode": d.get("mode"),
            "measured": d.get("measured"), "endpoint": d.get("endpoint"), "model": d.get("model"),
            "probe": d.get("probe"), "outputTail": (str(output)[-40:] if output is not None else None),
            "promptAuditHash": d.get("promptAuditHash"), "success": success,
        })
        time.sleep(0.2)
    total_wall_ms = round((time.perf_counter() - t0_all) * 1000, 2)
    ok_samples = [s for s in samples if s["success"]]
    client_lat = [s["clientMs"] for s in ok_samples]
    server_lat = [s["serverLatencyMs"] for s in ok_samples if s["serverLatencyMs"] is not None]
    total_tokens = sum(s["totalTokens"] for s in ok_samples)
    perf_ok = len(ok_samples) == n_samples

    # 5) 配额：登记高优先级低配额端点，首次命中后第二次应 QUOTA_EXCEEDED 并切到下一端点
    low_body = {
        "code": low_code, "provider": "aliyun-dashscope", "model": MODEL,
        "apiKeyRef": "env://" + KEY_ENV, "baseUrl": BASE_URL, "capabilities": ["chat"],
        "dataRegion": "CN", "quotaTokens": 1, "costPer1k": 0.01, "priority": 9999,
        "status": "ACTIVE",
    }
    low_reg = http("POST", "/model-gateway/endpoints", low_body, TOKEN)
    steps.append({"step": "register_low_quota_endpoint", "response": low_reg})
    q_agent = "d11201-quota-%s" % RUN_ID
    q1 = http("POST", "/model-gateway/invoke",
              {"capability": "chat", "prompt": PROMPT, "agentCode": q_agent,
               "correlationId": "d11201-%s-q1" % RUN_ID}, TOKEN)
    q2 = http("POST", "/model-gateway/invoke",
              {"capability": "chat", "prompt": PROMPT, "agentCode": q_agent,
               "correlationId": "d11201-%s-q2" % RUN_ID}, TOKEN)
    steps.append({"step": "quota_call_1", "response": q1})
    steps.append({"step": "quota_call_2", "response": q2})
    q1d = q1.get("data") if isinstance(q1.get("data"), dict) else {}
    q2d = q2.get("data") if isinstance(q2.get("data"), dict) else {}
    quota_hit_then_failover = (
        ok(q1) and q1d.get("endpoint") == low_code and q1d.get("degraded") is False
        and ok(q2) and any(str(a).startswith(low_code + ":QUOTA_EXCEEDED") for a in (q2d.get("attempts") or []))
        and q2d.get("endpoint") not in (None, low_code) and q2d.get("degraded") is False)

    # 6) 降级：simulateFailure=true 全部候选失败 → local-fallback
    dg = http("POST", "/model-gateway/invoke",
              {"capability": "chat", "prompt": PROMPT, "agentCode": "d11201-degrade-%s" % RUN_ID,
               "simulateFailure": True, "correlationId": "d11201-%s-degrade" % RUN_ID}, TOKEN)
    steps.append({"step": "degrade_simulate_failure", "response": dg})
    dgd = dg.get("data") if isinstance(dg.get("data"), dict) else {}
    degradation_ok = (ok(dg) and dgd.get("degraded") is True and dgd.get("fallback") == "local-rules"
                      and dgd.get("endpoint") == "local-fallback"
                      and any(str(a).endswith(":FAILED") for a in (dgd.get("attempts") or []))
                      and any(str(a) == "local-fallback:DEGRADED" for a in (dgd.get("attempts") or [])))

    # 7) 用量归集 + DB 对账
    usage = http("GET", "/model-gateway/usage?agentCode=%s" % agent, None, TOKEN)
    ud = usage.get("data") if isinstance(usage.get("data"), dict) else {}
    steps.append({"step": "usage_by_agent", "response": usage})
    db_usage = psql_json(
        "select coalesce(json_agg(t), '[]'::json) from ("
        "select count(*) as calls, coalesce(sum(prompt_tokens+completion_tokens),0) as tokens, "
        "coalesce(sum(cost),0) as cost, count(*) filter (where status <> 'OK') as failed "
        "from sys_model_usage where tenant_id='000000' and agent_code='" + agent + "') t")
    db_ep = psql_json(
        "select coalesce(json_agg(t), '[]'::json) from ("
        "select code, status, data_region, quota_tokens, priority, "
        "case when base_url is null then false else true end as has_base_url "
        "from sys_model_endpoint where tenant_id='000000' and code in ('" + ep_code + "','" + low_code + "')) t")
    usage_rows = db_usage.get("rows") or []
    usage_db_row = usage_rows[0] if usage_rows and isinstance(usage_rows[0], dict) else {}
    usage_ok = (ok(usage)
                and int(str(ud.get("calls") or 0)) == n_samples
                and int(str(ud.get("totalTokens") or 0)) == total_tokens
                and int(str(ud.get("degradedOrFailedCalls") or 0)) == 0
                and isinstance(ud.get("byEndpoint"), dict) and ep_code in ud["byEndpoint"]
                and isinstance(ud.get("byAgent"), dict) and agent in ud["byAgent"]
                and isinstance(ud.get("byTask"), dict) and str(task_id) in ud["byTask"])
    usage_db_ok = bool(usage_db_row and int(str(usage_db_row.get("calls") or 0)) == n_samples
                       and int(str(usage_db_row.get("tokens") or 0)) == total_tokens
                       and int(str(usage_db_row.get("failed") or 0)) == 0)

    assertions = {
        "login_ok": True,
        "model_eval_gate_allowed": gate_allowed,
        "endpoint_registered_active": endpoint_active,
        "routing_sensitive_requires_CN_and_unknown_degrades": routing_ok,
        "real_invoke_all_success": perf_ok,
        "tokens_measured_positive": total_tokens > 0,
        "quota_exceeded_triggers_failover": quota_hit_then_failover,
        "all_failed_degrades_to_local_fallback": degradation_ok,
        "usage_api_aggregates_by_endpoint_agent_task": usage_ok,
        "usage_db_readback_matches_api": usage_db_ok,
    }
    status = "passed" if all(assertions.values()) else "failed"
    out = {
        "task": "D1-12-01",
        "check": "E-PERF 模型网关真实调用时延样本 / 配额 / 降级 / 路由",
        "status": status,
        "executionKind": "live_http_model_gateway_perf",
        "scope": "live HTTP performance sampling through kernel Model Gateway (/model-gateway/invoke) on 8083 "
                 "with real upstream model calls; plus quota failover, all-failed local fallback and routing assertions",
        "runId": RUN_ID,
        "generatedAt": now(),
        "base": BASE,
        "script": "scripts/ai-native/live_d11201_perf.py",
        "modelVersion": MODEL,
        "baseUrlHost": host_of(BASE_URL),
        "apiKeyRef": "env://" + KEY_ENV,
        "endpointCode": ep_code,
        "lowQuotaEndpointCode": low_code,
        "agentCode": agent,
        "taskId": task_id,
        "auth": {"method": "POST /auth/login", "http": li.get("http"), "tokenAcquired": True},
        "samples": samples,
        "latencySummary": {
            "iterations": n_samples,
            "successes": len(ok_samples),
            "errors": n_samples - len(ok_samples),
            "wallMs": total_wall_ms,
            "clientLatencyMs": stats(client_lat),
            "serverLatencyMs": stats(server_lat),
            "totalTokens": total_tokens,
            "averageTokensPerCall": round(total_tokens / len(ok_samples), 2) if ok_samples else None,
            "budgetReadP95Ms": 300.0,
        },
        "routing": {"sensitiveCN": route_sensitive, "unknownCapability": route_unknown},
        "quota": {
            "lowQuotaTokens": 1,
            "call1": {"http": q1.get("http"), "code": q1.get("code"),
                      "endpoint": q1d.get("endpoint"), "degraded": q1d.get("degraded"),
                      "attempts": q1d.get("attempts"), "tokens": (int(q1d.get("promptTokens") or 0)
                                                                  + int(q1d.get("completionTokens") or 0))},
            "call2": {"http": q2.get("http"), "code": q2.get("code"),
                      "endpoint": q2d.get("endpoint"), "degraded": q2d.get("degraded"),
                      "attempts": q2d.get("attempts")},
        },
        "degradation": {"http": dg.get("http"), "code": dg.get("code"), "endpoint": dgd.get("endpoint"),
                        "degraded": dgd.get("degraded"), "fallback": dgd.get("fallback"),
                        "attempts": dgd.get("attempts"), "measured": dgd.get("measured"),
                        "reason": dgd.get("reason")},
        "usage": {"api": ud, "dbReadback": db_usage, "endpointDbRows": db_ep},
        "steps": steps,
        "assertions": assertions,
        "measurement": "对 8083 在线服务真实执行：/model-gateway/invoke 连续 %d 次真实上游调用（记录每次客户端/服务端时延与 tokens，取 p50/p95）、"
                       "/model-gateway/route 路由断言、低配额端点配额耗尽切流、simulateFailure 全失败降级 local-fallback、"
                       "/model-gateway/usage 与 psql 回读 sys_model_usage / sys_model_endpoint 对账"
                       % n_samples,
        "note": "凭据只经 env://%s 引用，证据不含密钥明文，baseUrl 仅保留主机名。" % KEY_ENV,
    }
    # 8) 清理：把本轮及历史遗留的 d11201-* 测试端点置为 INACTIVE（经登记接口 upsert，不直写库）
    cleanup = []
    eps = http("GET", "/model-gateway/endpoints", None, TOKEN)
    for ep in (eps.get("data") or []):
        code = str(ep.get("code") or "")
        if code.startswith("d11201-") and str(ep.get("status")) == "ACTIVE":
            cbody = {"code": code, "provider": ep.get("provider"), "model": ep.get("model"),
                     "apiKeyRef": "env://" + KEY_ENV, "baseUrl": BASE_URL,
                     "capabilities": ep.get("capabilities") or ["chat"],
                     "dataRegion": ep.get("dataRegion") or "CN",
                     "quotaTokens": ep.get("quotaTokens") or 1, "costPer1k": ep.get("costPer1k") or 0.01,
                     "priority": ep.get("priority") or 100, "status": "INACTIVE"}
            rc = http("POST", "/model-gateway/endpoints", cbody, TOKEN)
            rd = rc.get("data") if isinstance(rc.get("data"), dict) else {}
            cleanup.append({"code": code, "http": rc.get("http"), "codeStatus": rc.get("code"),
                            "msg": rc.get("msg"), "newStatus": rd.get("status")})
    steps.append({"step": "cleanup_test_endpoints", "cleanup": cleanup})
    out["cleanup"] = cleanup
    files = [dump("e_perf.json", out), dump("live_e_perf.json", out)]
    print("[d11201] status=%s assertions=%s" % (status, json.dumps(assertions, ensure_ascii=False)))
    print("[d11201] latency client=%s server=%s tokens=%d ok=%d/%d" % (
        json.dumps(out["latencySummary"]["clientLatencyMs"]),
        json.dumps(out["latencySummary"]["serverLatencyMs"]),
        total_tokens, len(ok_samples), n_samples))
    print("[d11201] files=" + json.dumps(files, ensure_ascii=False))
    return 0 if status == "passed" else 1


if __name__ == "__main__":
    raise SystemExit(main())
