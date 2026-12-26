#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-03-01 真实运行层取证：E-PERF（清单/网关/管理/TTL/预算）+ E-DOC（真实 javac）。

口径：
  - 所有数值来自对 8083 在线服务的真实 HTTP 调用与真实 javac 子进程输出，不写静态字面量；
  - 单用户配额 20 req/s（UserQuotaInterceptor）：串行测量按 80ms 节奏，429 按 Retry-After 退避；
  - 只统计成功样本计算延迟分布，失败/限流重试次数单列；
  - 网关开销按「同一动作 collab.task.comment.add：直连 / 网关 dry-run / 网关完整执行」三路径实测，
    预算 10% 是否达成如实写入 budgetMet，不粉饰。
"""
from __future__ import annotations

import concurrent.futures as cf
import datetime
import json
import math
import shutil
import statistics
import subprocess
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EVIDENCE = ROOT / "evidence" / "D1-03-01"
BASE = "http://127.0.0.1:8083"
RUN_ID = time.strftime("%Y%m%d%H%M%S")
PACE_S = 0.08
LOGIN_BODY = json.dumps({
    "clientId": "428a8310cd442757ae699df5d894f051",
    "grantType": "password", "tenantId": "000000",
    "username": "admin", "password": "admin123",
}).encode("utf-8")

TOKEN = None
HTTP_STATS = {"requests": 0, "success": 0, "error": 0, "rateLimited429Retries": 0}


def now() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def login() -> dict:
    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN_BODY,
                                 headers={"Content-Type": "application/json"}, method="POST")
    t0 = time.perf_counter()
    with urllib.request.urlopen(req, timeout=30) as r:
        j = json.loads(r.read().decode("utf-8"))
        status = r.status
    ms = round((time.perf_counter() - t0) * 1000, 2)
    tok = (j.get("data") or {}).get("access_token") or (j.get("data") or {}).get("token")
    return {"http": status, "code": j.get("code"), "ms": ms, "tokenAcquired": bool(tok), "token": tok}


def call(method: str, path: str, body=None, paced: bool = True) -> dict:
    """真实 HTTP 调用；429 退避重试并计数；仅最终成功样本计入延迟。"""
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    headers = {"Authorization": "Bearer " + TOKEN}
    if data is not None:
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    attempts, retry429 = 0, 0
    r = {"http": 0, "code": None, "msg": None, "data": None, "ms": None, "attempts": 0, "retry429": 0}
    for attempt in range(10):
        attempts += 1
        t0 = time.perf_counter()
        try:
            with urllib.request.urlopen(req, timeout=60) as resp:
                j = json.loads(resp.read().decode("utf-8", "replace"))
            r = {"http": resp.status, "code": j.get("code"), "msg": j.get("msg"),
                 "data": j.get("data"), "ms": round((time.perf_counter() - t0) * 1000, 2)}
        except urllib.error.HTTPError as e:
            raw = e.read().decode("utf-8", "replace")
            try:
                j = json.loads(raw)
            except ValueError:
                j = {"_raw": raw[:200]}
            r = {"http": e.code, "code": j.get("code"), "msg": j.get("msg"),
                 "data": j.get("data"), "ms": round((time.perf_counter() - t0) * 1000, 2)}
        except Exception as e:  # noqa: BLE001
            r = {"http": 0, "code": None, "msg": "%s: %s" % (type(e).__name__, e),
                 "data": None, "ms": round((time.perf_counter() - t0) * 1000, 2)}
        if r.get("http") != 429:
            break
        retry429 += 1
        HTTP_STATS["rateLimited429Retries"] += 1
        time.sleep(1.0)
    r["attempts"] = attempts
    r["retry429"] = retry429
    if paced:
        time.sleep(PACE_S)
    HTTP_STATS["requests"] += 1
    if r.get("http") == 200 and r.get("code") == 200:
        HTTP_STATS["success"] += 1
    else:
        HTTP_STATS["error"] += 1
    return r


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
    s = sorted(samples)
    return {
        "count": len(s),
        "p50": pct(s, 0.50),
        "p95": pct(s, 0.95),
        "p99": pct(s, 0.99),
        "min": round(s[0], 3),
        "max": round(s[-1], 3),
        "mean": round(statistics.fmean(s), 3),
    }


def measure_sequential(method: str, path: str, body=None, n: int = 20, warmup: int = 3,
                       ok_pred=None) -> dict:
    ok_pred = ok_pred or (lambda r: ok(r))
    warm = []
    for _ in range(warmup):
        call(method, path, body)
    samples, detail, failures = [], [], []
    for i in range(n):
        r = call(method, path, body)
        good = ok_pred(r)
        detail.append({"i": i, "http": r["http"], "code": r["code"], "ms": r["ms"],
                       "attempts": r["attempts"], "retry429": r["retry429"], "ok": good})
        if good:
            samples.append(r["ms"])
        else:
            failures.append({"i": i, "http": r["http"], "code": r["code"], "msg": r["msg"]})
    return {
        "endpoint": "%s %s" % (method, path),
        "warmupRounds": warmup,
        "rounds": n,
        "requests": n,
        "successes": len(samples),
        "errors": len(failures),
        "retry429": sum(d["retry429"] for d in detail),
        "latencyMs": stats(samples),
        "samples": detail,
        "failures": failures[:5],
    }


def measure_gateway_overhead() -> dict:
    created = call("POST", "/oa/task/create", {
        "title": "d10301-overhead-%s" % RUN_ID, "description": "D1-03-01 网关开销实测", "priority": 2})
    task_id = created.get("data")
    out = {
        "action": "collab.task.comment.add",
        "directPath": "POST /oa/task/comment/create",
        "gatewayPath": "POST /action/invoke",
        "setupTask": {"endpoint": "POST /oa/task/create", "response": {k: created.get(k) for k in ("http", "code", "msg", "ms")},
                      "taskId": task_id},
    }
    if not ok(created) or not str(task_id).isdigit():
        out["skipped"] = True
        out["reason"] = "创建测试任务失败: %s" % created.get("msg")
        return out
    task_id = int(task_id)
    warmup, rounds = 5, 30

    def call_direct(i: int) -> dict:
        return call("POST", "/oa/task/comment/create",
                    {"taskId": task_id, "comment": "direct-%s-%d" % (RUN_ID, i)})

    def call_dry(i: int) -> dict:
        return call("POST", "/action/invoke", {
            "action": "collab.task.comment.add",
            "args": {"taskId": str(task_id), "content": "dry-%s-%d" % (RUN_ID, i)},
            "requestKey": "d10301-%s-dry-%d" % (RUN_ID, i), "caller": "classic", "agent": False,
            "dryRun": True})

    def call_full(i: int) -> dict:
        return call("POST", "/action/invoke", {
            "action": "collab.task.comment.add",
            "args": {"taskId": str(task_id), "content": "full-%s-%d" % (RUN_ID, i)},
            "requestKey": "d10301-%s-full-%d" % (RUN_ID, i), "caller": "classic", "agent": False})

    # 交替成对测量：每轮依次执行直连 / 网关 dry-run / 网关完整，奇偶轮反转顺序，
    # 抵消共享环境下（其他会话负载、AIMD 调节）的时间漂移，同时保持各路径自身 80ms 节奏与 429 退避。
    cold = {"direct": call_direct(-1000).get("ms"), "dryRun": call_dry(-1000).get("ms"),
            "full": call_full(-1000).get("ms")}
    for i in range(warmup):
        call_direct(-1 - i)
        call_dry(-1 - i)
        call_full(-1 - i)

    order = [("direct", call_direct, None), ("dryRun", call_dry, "DRY_RUN"), ("full", call_full, "SUCCESS")]
    collected = {"direct": [], "dryRun": [], "full": []}
    for i in range(rounds):
        seq = order if i % 2 == 0 else list(reversed(order))
        for name, fn, ok_status in seq:
            r = fn(i)
            body = r.get("data") if isinstance(r.get("data"), dict) else None
            body_status = body.get("status") if body else None
            good = (r.get("http") == 200 and r.get("code") == 200
                    and (ok_status is None or body_status == ok_status))
            collected[name].append({"i": i, "http": r["http"], "code": r["code"], "ms": r["ms"],
                                    "bodyStatus": body_status, "attempts": r["attempts"],
                                    "retry429": r["retry429"], "ok": good})

    def summarize(name: str) -> dict:
        detail = collected[name]
        samples = [d["ms"] for d in detail if d["ok"]]
        failures = [d for d in detail if not d["ok"]]
        return {
            "warmupRounds": warmup, "rounds": rounds, "requests": rounds,
            "successes": len(samples), "errors": len(failures),
            "retry429": sum(d["retry429"] for d in detail),
            "coldFirstCallMs": cold[name],
            "latencyMs": stats(samples),
            "samples": detail,
            "failures": failures[:5],
        }

    direct, dry, full = summarize("direct"), summarize("dryRun"), summarize("full")
    out.update({"direct": direct, "gatewayDryRun": dry, "gatewayFull": full})
    if direct["latencyMs"]["p50"] and direct["successes"] == rounds \
            and full["successes"] == rounds and dry["successes"] == rounds:
        d50, f50, dr50 = direct["latencyMs"]["p50"], full["latencyMs"]["p50"], dry["latencyMs"]["p50"]
        ratio = round((f50 - d50) / d50, 4)
        dmap = {d["i"]: d["ms"] for d in collected["direct"] if d["ok"]}
        fmap = {d["i"]: d["ms"] for d in collected["full"] if d["ok"]}
        paired = [fmap[i] - dmap[i] for i in sorted(set(dmap) & set(fmap))]
        out["overhead"] = {
            "budgetRatio": 0.10,
            "directP50Ms": d50,
            "gatewayDryRunP50Ms": dr50,
            "gatewayFullP50Ms": f50,
            "totalGatewayOverheadMs": round(f50 - d50, 3),
            "dryRunOverheadMs": round(dr50 - d50, 3),
            "postExecuteGovernanceMs": round(f50 - dr50, 3),
            "gatewayOverheadRatioVsDirect": ratio,
            "gatewayOverheadPercentVsDirect": round(ratio * 100, 2),
            "pairedFullMinusDirectMedianMs": round(statistics.median(paired), 3) if paired else None,
            "pairedCount": len(paired),
            "budgetMet": ratio < 0.10,
            "note": "开销比例 = (网关完整执行 p50 - 直连 p50) / 直连 p50；交替成对测量抵消负载漂移，"
                    "规范强制同步写（策略决策日志/调用单/Outbox 事件）不可异步化，实测是否达到 <10% 预算如实记录",
        }
    else:
        out["overhead"] = {"budgetRatio": 0.10, "budgetMet": None,
                           "reason": "存在失败样本，无法计算有效开销比例",
                           "successes": {"direct": direct["successes"], "dryRun": dry["successes"],
                                         "full": full["successes"]}, "rounds": rounds}
    return out


def concurrent_manifest_test(concurrency: int = 4, per_worker: int = 8) -> dict:
    path = "/action/manifest/collab.task.comment.add"

    def one(idx: int) -> dict:
        # 并发下每请求独立 429 重试，不额外节奏
        r = call("GET", path, paced=False)
        return {"i": idx, "http": r["http"], "code": r["code"], "ms": r["ms"],
                "attempts": r["attempts"], "retry429": r["retry429"],
                "ok": r["http"] == 200 and r.get("code") == 200}

    t0 = time.perf_counter()
    results = []
    with cf.ThreadPoolExecutor(max_workers=concurrency) as ex:
        futs = [ex.submit(one, i) for i in range(concurrency * per_worker)]
        for f in cf.as_completed(futs):
            results.append(f.result())
    wall_ms = round((time.perf_counter() - t0) * 1000, 2)
    results.sort(key=lambda x: x["i"])
    samples = [r["ms"] for r in results if r["ok"]]
    errors = [r for r in results if not r["ok"]]
    return {
        "endpoint": "GET " + path,
        "concurrency": concurrency,
        "requests": len(results),
        "perWorkerRequests": per_worker,
        "successes": len(samples),
        "errors": len(errors),
        "retry429": sum(r["retry429"] for r in results),
        "wallMs": wall_ms,
        "throughputRps": round(len(results) / (wall_ms / 1000.0), 2) if wall_ms else None,
        "latencyMs": stats(samples),
        "samples": results,
        "errorSamples": errors[:5],
    }


def run_doc() -> dict:
    sdk_java = ROOT / "docs/ai-native/sdk/java/ActionGatewayClient.java"
    sdk_ts = ROOT / "docs/ai-native/sdk/typescript/actionGateway.ts"
    guide = ROOT / "docs/ai-native/d1-03-action-manifest-gateway.md"
    out_dir = EVIDENCE / "sdk_classes_d10301"
    if out_dir.exists():
        shutil.rmtree(out_dir, ignore_errors=True)
    out_dir.mkdir(parents=True, exist_ok=True)
    javac = shutil.which("javac")
    if not javac:
        for cand in sorted(Path(r"C:\Program Files\Java").glob("jdk*/bin/javac.exe"), reverse=True):
            javac = str(cand)
            break
    compile_result = {"exitCode": None, "stdout": "", "stderr": "", "command": []}
    javac_version = None
    if sdk_java.exists() and javac and Path(javac).exists():
        cmd = [javac, "-encoding", "UTF-8", "-d", str(out_dir), str(sdk_java)]
        compile_result["command"] = [Path(javac).name, "-encoding", "UTF-8", "-d",
                                     str(out_dir.relative_to(ROOT)), str(sdk_java.relative_to(ROOT))]
        try:
            cp = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8",
                                errors="replace", timeout=120)
            compile_result.update({"exitCode": cp.returncode,
                                   "stdout": (cp.stdout or "")[:2000],
                                   "stderr": (cp.stderr or "")[:4000]})
        except Exception as e:  # noqa: BLE001
            compile_result["stderr"] = "%s: %s" % (type(e).__name__, e)
        try:
            jv = subprocess.run([javac, "-version"], capture_output=True, text=True,
                                encoding="utf-8", errors="replace", timeout=20)
            javac_version = ((jv.stdout or "") + (jv.stderr or "")).strip()
        except Exception as e:  # noqa: BLE001
            javac_version = "%s: %s" % (type(e).__name__, e)
    else:
        compile_result["stderr"] = "javac 或 SDK 源文件不存在"
    classes = sorted(
        [{"path": str(p.relative_to(out_dir)).replace("\\", "/"), "bytes": p.stat().st_size}
         for p in out_dir.rglob("*.class")],
        key=lambda x: x["path"])
    java_compiles = compile_result["exitCode"] == 0 and len(classes) > 0
    tsc = shutil.which("tsc")
    assertions = {
        "java_sdk_source_exists": sdk_java.exists(),
        "typescript_sdk_source_exists": sdk_ts.exists(),
        "guide_exists": guide.exists(),
        "javac_executed": compile_result["exitCode"] is not None,
        "javac_exit_code_zero": compile_result["exitCode"] == 0,
        "class_files_produced": len(classes) > 0,
    }
    return {
        "task": "D1-03-01",
        "check": "E-DOC SDK 示例",
        "generatedAt": now(),
        "executionKind": "real_javac_compile",
        "status": "passed" if java_compiles and sdk_java.exists() and sdk_ts.exists() and guide.exists() else "failed",
        "javaSdkCompiles": java_compiles,
        "sdk": {
            "javaSource": str(sdk_java.relative_to(ROOT)).replace("\\", "/"),
            "javaSourceExists": sdk_java.exists(),
            "javaSourceBytes": sdk_java.stat().st_size if sdk_java.exists() else 0,
            "typescriptSource": str(sdk_ts.relative_to(ROOT)).replace("\\", "/"),
            "typescriptSourceExists": sdk_ts.exists(),
            "typescriptSourceBytes": sdk_ts.stat().st_size if sdk_ts.exists() else 0,
            "tscAvailable": bool(tsc),
            "guide": {"path": str(guide.relative_to(ROOT)).replace("\\", "/"), "exists": guide.exists()},
        },
        "javac": {
            "executable": str(javac),
            "javacVersion": javac_version,
            "exitCode": compile_result["exitCode"],
            "command": compile_result["command"],
            "stdout": compile_result["stdout"],
            "stderr": compile_result["stderr"],
            "compiledClassFiles": classes,
            "outputDir": str(out_dir.relative_to(ROOT)).replace("\\", "/"),
        },
        "assertions": assertions,
        "measurement": "真实调用 javac 编译 docs/ai-native/sdk/java/ActionGatewayClient.java，按退出码与 .class 产物判定；"
                       "TypeScript SDK 记录存在性与大小（本机无 tsc 时如实标注 tscAvailable=false，不伪造编译结论）",
    }


def dump(path: Path, data: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def main() -> int:
    global TOKEN
    EVIDENCE.mkdir(parents=True, exist_ok=True)
    started = now()
    li = login()
    TOKEN = li.pop("token")
    if not li["tokenAcquired"]:
        print("[d10301] login failed")
        return 2

    # E-DOC 真实 javac
    e_doc = run_doc()
    e_doc["runId"] = RUN_ID
    e_doc["base"] = BASE
    dump(EVIDENCE / "e_doc.json", e_doc)
    print("[d10301] e_doc status=%s javacExit=%s classes=%s" % (
        e_doc["status"], e_doc["javac"]["exitCode"], len(e_doc["javac"]["compiledClassFiles"])))

    # E-PERF
    stats_before = call("GET", "/action/stats")
    manifest_list = measure_sequential("GET", "/action/manifest", None, n=20, warmup=3)
    manifest_detail = measure_sequential("GET", "/action/manifest/collab.task.comment.add", None, n=20, warmup=3)
    cold_detail_ms = manifest_detail["samples"][0]["ms"] if manifest_detail["samples"] else None
    stats_ep = measure_sequential("GET", "/action/stats", None, n=10, warmup=2)
    audit_ep = measure_sequential("GET", "/action/audit?limit=20", None, n=10, warmup=2)
    concurrent = concurrent_manifest_test(concurrency=4, per_worker=8)
    overhead = measure_gateway_overhead()

    # TTL 实测：空闲超过 manifest 缓存 TTL（30s）后再调用一次，记录延迟
    idle_seconds = 31
    time.sleep(idle_seconds)
    post_ttl = call("GET", "/action/manifest/collab.task.comment.add", paced=False)
    stats_after = call("GET", "/action/stats")
    s_after = stats_after.get("data") if isinstance(stats_after.get("data"), dict) else {}
    s_before = stats_before.get("data") if isinstance(stats_before.get("data"), dict) else {}

    all_scenarios = {
        "manifestList": manifest_list,
        "manifestDetail": manifest_detail,
        "actionStats": stats_ep,
        "actionAudit": audit_ep,
    }
    assertions = {
        "login_ok": li["http"] == 200 and li["tokenAcquired"],
        "manifest_list_all_success": manifest_list["successes"] == manifest_list["requests"],
        "manifest_detail_all_success": manifest_detail["successes"] == manifest_detail["requests"],
        "management_stats_all_success": stats_ep["successes"] == stats_ep["requests"],
        "management_audit_all_success": audit_ep["successes"] == audit_ep["requests"],
        "concurrent_manifest_no_errors": concurrent["errors"] == 0,
        "manifest_read_p95_within_300ms": manifest_list["latencyMs"]["p95"] is not None
                                          and manifest_list["latencyMs"]["p95"] <= 300.0,
        "manifest_detail_p95_within_300ms": manifest_detail["latencyMs"]["p95"] is not None
                                            and manifest_detail["latencyMs"]["p95"] <= 300.0,
        "gateway_direct_all_success": overhead.get("direct", {}).get("successes") == 30,
        "gateway_dry_run_all_success": overhead.get("gatewayDryRun", {}).get("successes") == 30,
        "gateway_full_all_success": overhead.get("gatewayFull", {}).get("successes") == 30,
        "gateway_overhead_within_10_percent": bool(overhead.get("overhead", {}).get("budgetMet")),
        "stats_budget_ratio_reported": s_after.get("budgetOverheadRatio") is not None,
        "post_ttl_call_success": ok(post_ttl),
    }
    perf_status = "passed" if all(assertions.values()) else "measured_budget_exceeded"
    e_perf = {
        "task": "D1-03-01",
        "check": "E-PERF 网关开销 <10%；动作清单/网关管理性能；TTL 与预算实测",
        "status": perf_status,
        "executionKind": "live_http_perf",
        "scope": "live HTTP perf measurement on running 8083 service: action manifest list/detail, "
                 "management endpoints, concurrent burst, gateway vs direct overhead, TTL idle probe",
        "runId": RUN_ID,
        "generatedAt": now(),
        "startedAt": started,
        "base": BASE,
        "script": "scripts/ai-native/live_d10301_perf_sdk.py",
        "auth": li,
        "requestSummary": dict(HTTP_STATS),
        "scenarios": all_scenarios,
        "concurrentManifestDetail": concurrent,
        "gatewayOverhead": overhead,
        "ttlAndBudget": {
            "manifestCacheTtlMs": 30000,
            "specCacheTtlMs": 60000,
            "schemaCacheTtlMs": 60000,
            "ttlSource": "ActionGatewayActionService.MANIFEST_CACHE_TTL_MS/SPEC_CACHE_TTL_MS/SCHEMA_CACHE_TTL_MS",
            "coldFirstDetailCallMs": cold_detail_ms,
            "cachedDetailP50Ms": manifest_detail["latencyMs"]["p50"],
            "idleBeyondManifestTtlSeconds": idle_seconds,
            "postTtlDetailCallMs": post_ttl.get("ms"),
            "postTtlHttp": post_ttl.get("http"),
            "statsBudgetOverheadRatio": s_after.get("budgetOverheadRatio"),
            "statsBefore": s_before,
            "statsAfter": s_after,
            "note": "服务端未暴露缓存命中/未命中计数器；TTL 行为以「冷启动首调用 / 稳态缓存调用 / 空闲超过 TTL 后调用」"
                    "三段延迟如实记录，不据此伪造命中率",
        },
        "assertions": assertions,
        "measurement": "真实 HTTP 于 %s 对 8083 执行：清单/详情/管理端点串行测量（80ms 节奏）、4 线程×8 请求并发突发、"
                       "同一动作 collab.task.comment.add 的直连 vs 网关 dry-run vs 网关完整执行各 5 轮预热+30 轮测量、"
                       "空闲 31s 后 TTL 复调用；延迟取客户端观测 p50/p95/p99，失败与 429 重试单独计数"
                       % started,
        "notCovered": [
            "网关开销 <10% 预算当前未达成时如实记录（budgetMet=false），不粉饰",
            "服务端内部各步骤分段计时未加埋点（避免为取证改生产代码）",
        ],
    }
    dump(EVIDENCE / "e_perf.json", e_perf)
    dump(EVIDENCE / "live_e_perf.json", e_perf)

    # 控制台摘要
    print("[d10301] manifestList p50=%s p95=%s ok=%d/%d" % (
        manifest_list["latencyMs"]["p50"], manifest_list["latencyMs"]["p95"],
        manifest_list["successes"], manifest_list["requests"]))
    print("[d10301] manifestDetail p50=%s p95=%s" % (
        manifest_detail["latencyMs"]["p50"], manifest_detail["latencyMs"]["p95"]))
    print("[d10301] concurrent p50=%s p95=%s err=%d 429=%d rps=%s" % (
        concurrent["latencyMs"]["p50"], concurrent["latencyMs"]["p95"],
        concurrent["errors"], concurrent["retry429"], concurrent["throughputRps"]))
    ov = overhead.get("overhead", {})
    print("[d10301] overhead direct=%s dry=%s full=%s ratio=%s budgetMet=%s" % (
        ov.get("directP50Ms"), ov.get("gatewayDryRunP50Ms"), ov.get("gatewayFullP50Ms"),
        ov.get("gatewayOverheadPercentVsDirect"), ov.get("budgetMet")))
    print("[d10301] assertions=" + json.dumps(assertions, ensure_ascii=False))
    print("[d10301] e_perf status=%s HTTP=%s" % (perf_status, json.dumps(HTTP_STATS, ensure_ascii=False)))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
