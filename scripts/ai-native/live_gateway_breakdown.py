#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-03-01 网关开销分解实测：直连 / 网关 dry-run / 网关完整执行 三条路径对比。

目的：把网关相对直连的额外耗时拆成「执行前治理（契约+策略决策+幂等读）」与
「执行后治理（调用单 + 事务 Outbox）」两段，量化哪些开销是规范强制的同步写，
无法通过缓存消除。只记录真实请求与真实响应，不编造数值。
"""
from __future__ import annotations

import datetime
import json
import statistics
import sys
import time
import urllib.error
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
N = 30
WARMUP = 5
PACE_S = 0.08  # 单用户配额 20 req/s → 80ms 节奏，遵守生产限流


def now() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def login() -> str:
    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN_BODY,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=30) as r:
        j = json.loads(r.read().decode("utf-8"))
    tok = (j.get("data") or {}).get("access_token") or (j.get("data") or {}).get("token")
    if not tok:
        raise SystemExit("login failed")
    return tok


def call(method: str, path: str, body=None) -> dict:
    """真实调用；遇 429（UserQuotaInterceptor 单用户令牌桶）按 Retry-After:1 退避重试，
    并在请求间保持固定节奏，遵守生产配额而不是绕过它。仅成功那次计入延迟样本。"""
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    headers = {"Authorization": "Bearer " + TOKEN}
    if data is not None:
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    r: dict = {}
    for attempt in range(6):
        t0 = time.perf_counter()
        try:
            with urllib.request.urlopen(req, timeout=60) as resp:
                j = json.loads(resp.read().decode("utf-8", "replace"))
            r = {"http": resp.status, "code": j.get("code"), "msg": j.get("msg"),
                 "data": j.get("data"), "ms": round((time.perf_counter() - t0) * 1000, 2),
                 "attempts": attempt + 1}
        except urllib.error.HTTPError as e:
            raw = e.read().decode("utf-8", "replace")
            try:
                j = json.loads(raw)
            except ValueError:
                j = {"_raw": raw[:200]}
            r = {"http": e.code, "code": j.get("code"), "msg": j.get("msg"),
                 "data": j.get("data"), "ms": round((time.perf_counter() - t0) * 1000, 2),
                 "attempts": attempt + 1}
        except Exception as e:  # noqa: BLE001
            r = {"http": 0, "code": None, "msg": "%s: %s" % (type(e).__name__, e),
                 "data": None, "ms": round((time.perf_counter() - t0) * 1000, 2),
                 "attempts": attempt + 1}
        if r.get("http") != 429:
            break
        time.sleep(1.0)
    time.sleep(PACE_S)
    return r


def ok(r: dict) -> bool:
    return r.get("http") == 200 and r.get("code") == 200


def stats(samples: list[float]) -> dict:
    if not samples:
        return {"count": 0}
    s = sorted(samples)
    return {
        "count": len(s),
        "p50": round(statistics.median(s), 3),
        "min": round(s[0], 3),
        "max": round(s[-1], 3),
        "mean": round(statistics.fmean(s), 3),
    }


def main() -> int:
    global TOKEN
    TOKEN = login()
    run_id = time.strftime("%Y%m%d%H%M%S")

    created = call("POST", "/oa/task/create", {
        "title": "网关开销分解 %s" % run_id, "description": "分解实测", "priority": 2})
    task_id = created.get("data")
    if not ok(created) or not str(task_id).isdigit():
        print("[breakdown] 无法创建测试任务: %s" % json.dumps(created, ensure_ascii=False)[:300])
        return 2
    task_id = int(task_id)

    direct, dry, full = [], [], []
    dry_samples, full_samples = [], []

    def call_direct(i: int) -> dict:
        # 直连接口字段名是 comment（传 content 会 HTTP 400）；基线必须与网关执行同一业务动作
        return call("POST", "/oa/task/comment/create",
                    {"taskId": task_id, "comment": "direct-%s-%d" % (run_id, i)})

    def call_dry(i: int) -> dict:
        # 网关入参按 Action input_schema 校验：taskId 必须是 string（传 int 会 ACTION_SCHEMA_INVALID）
        return call("POST", "/action/invoke", {
            "action": "collab.task.comment.add",
            "args": {"taskId": str(task_id), "content": "dry-%s-%d" % (run_id, i)},
            "requestKey": "bd-%s-dry-%d" % (run_id, i), "caller": "classic", "agent": False,
            "dryRun": True})

    def call_full(i: int) -> dict:
        return call("POST", "/action/invoke", {
            "action": "collab.task.comment.add",
            "args": {"taskId": str(task_id), "content": "full-%s-%d" % (run_id, i)},
            "requestKey": "bd-%s-full-%d" % (run_id, i), "caller": "classic", "agent": False})

    def measure(fn, label, ok_statuses=("SUCCESS",)):
        """分阶段测量：先预热再统计，避免上一条路径的缓存/JIT 污染下一条；冷启动首调用单独记录。"""
        cold = fn(-1000)
        for i in range(WARMUP):
            fn(-1 - i)
        samples, detail, failures = [], [], []
        for i in range(N):
            r = fn(i)
            body = r.get("data") if isinstance(r.get("data"), dict) else None
            body_status = body.get("status") if body else None
            # 直连接口无 body.status；网关 dry-run 返回 DRY_RUN、完整执行返回 SUCCESS
            good = r.get("http") == 200 and r.get("code") == 200 and (
                body_status is None or body_status in ok_statuses)
            detail.append({"i": i, "http": r["http"], "code": r["code"], "ms": r["ms"],
                           "bodyStatus": body_status, "attempts": r.get("attempts")})
            # 只统计成功样本：失败/限流响应不能当作延迟样本（否则基线与开销都失真）
            if good:
                samples.append(r["ms"])
            else:
                failures.append({"i": i, "http": r.get("http"), "code": r.get("code"),
                                 "msg": r.get("msg"), "bodyStatus": body_status,
                                 "bodyCode": (body or {}).get("code"),
                                 "bodyMessage": (body or {}).get("message")})
        return samples, detail, cold, failures

    direct, _, direct_cold, direct_fail = measure(call_direct, "direct")
    dry, dry_samples, dry_cold, dry_fail = measure(call_dry, "dry", ("DRY_RUN",))
    full, full_samples, full_cold, full_fail = measure(call_full, "full")

    d, dr, f = stats(direct), stats(dry), stats(full)
    # 稳态窗口：只取各阶段最后 1/3 样本，剔除低频/冷启动期（JIT 未充分预热）影响
    tail = max(10, len(direct) // 3)
    d_ss, dr_ss, f_ss = stats(direct[-tail:]), stats(dry[-tail:]), stats(full[-tail:])

    def decompose(base, gw_dry, gw_full):
        pre = round(gw_dry["p50"] - base["p50"], 3) if gw_dry.get("count") and base.get("count") else None
        post = round(gw_full["p50"] - gw_dry["p50"], 3) if gw_full.get("count") and gw_dry.get("count") else None
        total = round(gw_full["p50"] - base["p50"], 3) if gw_full.get("count") and base.get("count") else None
        ratio = round(total / base["p50"], 4) if total is not None and base.get("p50") else None
        return {"preExecuteGovernanceMs": pre, "postExecuteGovernanceMs": post,
                "totalGatewayOverheadMs": total, "overheadRatioVsDirect": ratio}

    all_decomp = decompose(d, dr, f)
    ss_decomp = decompose(d_ss, dr_ss, f_ss)

    out = {
        "task": "D1-03-01", "check": "E-PERF 网关开销分解（直连 / dry-run / 完整）",
        "generatedAt": now(), "base": BASE, "runId": run_id, "taskId": task_id, "rounds": N,
        "warmupRounds": WARMUP, "paceSeconds": PACE_S,
        "directLatencyMs": d, "gatewayDryRunLatencyMs": dr, "gatewayFullLatencyMs": f,
        "steadyState": {
            "window": "各阶段最后 %d 个成功样本" % tail,
            "directLatencyMs": d_ss, "gatewayDryRunLatencyMs": dr_ss, "gatewayFullLatencyMs": f_ss,
            "decomposition": ss_decomp,
        },
        "coldFirstCallMs": {"direct": direct_cold.get("ms"), "dryRun": dry_cold.get("ms"),
                            "full": full_cold.get("ms")},
        "failures": {"direct": len(direct_fail), "dryRun": len(dry_fail), "full": len(full_fail),
                     "samples": {"direct": direct_fail[:5], "dryRun": dry_fail[:5], "full": full_fail[:5]}},
        "decomposition": {
            **all_decomp,
            "note": "pre = dry-run p50 - 直连 p50（契约解析+策略决策与决策日志+幂等读+Schema 校验，不含业务写）；"
                    "post = 完整 p50 - dry-run p50（业务写 + 调用单落库 + 事务 Outbox 事件发布）；"
                    "两者中的写操作均为规范强制同步写（策略决策日志/调用单/Outbox），不能异步化，否则违反 D1-05-01 与 D1-04-01。",
        },
        "overheadRatioVsDirect": all_decomp["overheadRatioVsDirect"],
        "overheadRatioVsDirectSteadyState": ss_decomp["overheadRatioVsDirect"],
        "budgetOverheadRatio": 0.10,
        "samples": {"dryRun": dry_samples, "full": full_samples},
        "measurement": ("同一 taskId 上顺序真实调用三条路径各 %d 次（%d 轮预热，%.0fms 节奏，429 退避重试），"
                        "只统计成功样本，取客户端观测 p50；另给稳态窗口（各阶段最后 1/3 样本）"
                        "以剔除低频冷启动期的影响" % (N, WARMUP, PACE_S * 1000)),
        "notCovered": [
            "服务端内部各步骤分段计时（未加埋点，避免为取证改生产代码）",
            "异步审计/批量写方案：会削弱 D1-04-01 事务 Outbox 与 D1-05-01 决策日志语义，未采纳",
        ],
    }
    p = EVIDENCE / "D1-03-01" / "live_e_perf_breakdown.json"
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(out, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("[breakdown] all: direct=%s dry=%s full=%s ratio=%s | steady: direct=%s dry=%s full=%s ratio=%s | fail=%s/%s/%s" % (
        d.get("p50"), dr.get("p50"), f.get("p50"), all_decomp["overheadRatioVsDirect"],
        d_ss.get("p50"), dr_ss.get("p50"), f_ss.get("p50"), ss_decomp["overheadRatioVsDirect"],
        len(direct_fail), len(dry_fail), len(full_fail)))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
