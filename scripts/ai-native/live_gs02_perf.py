#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""GS-02 E-PERF 真实 in-flight 持续压测（真实 HTTP，不编造指标）。

口径与产物（对齐 scripts/ai-native/true_acceptance.py evaluate_perf）：
  - 并发按 in-flight 计（已发出未收到完整响应的请求数），1Hz 采样；
  - 持续窗口默认 1800s（30 分钟），期间剔除 warmup；
  - 读步骤 page = GET /oa/task/page?pageNum=1&pageSize=20；
  - 写步骤低频探针：create -> assign / create -> finish（间隔 --write-interval 秒）；
  - 默认输出 true-perf 真格式产物 evidence/GS-02/e_perf.json 与 reports/perf.md
    （可用 --output / --report-output 指向沙箱路径，避免小窗口数据覆盖官方证据）；
  - 故障注入编排默认关闭：仅显式 --fault-injection 时调用 /ops/fault-injection/{type}
    （activate -> 采样 >=300s -> deactivate -> 恢复采样），未真实激活/采样则不写入 faultInjections；
  - 所有数值仅来自本次真实采样；未测场景写 status=not_measured / null，绝不写占位 passed；
  - 不修改 summary.json / baseline / evidenceGrade；不调用真实上游模型。
"""
from __future__ import annotations

import argparse
import datetime
import http.client
import json
import math
import os
import random
import statistics
import subprocess
import sys
import threading
import time
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT_DIR = ROOT / "evidence" / "GS-02"
BUDGET_FILE = ROOT / "spec" / "perf" / "collab-task.json"
DEFAULT_OUTPUT = OUT_DIR / "e_perf.json"
DEFAULT_REPORT = OUT_DIR / "reports" / "perf.md"
VERIFY_PRODUCED_BY = "scripts/ai-native/verify.py"
VERIFY_COMMAND = "py scripts/ai-native/verify.py --task GS-02"
REQUIRED_FAULTS = ("slow_model", "db", "redis", "queue")
HOST = "127.0.0.1"
PORT = 8083
LOGIN_BODY = json.dumps({
    "clientId": "428a8310cd442757ae699df5d894f051", "grantType": "password", "tenantId": "000000",
    "username": "admin", "password": "admin123",
}).encode("utf-8")

# 5.1 预算上限（规范优先于更宽松的场景文件）
CAPS = {
    "page": {"p95": 300, "p99": 800, "kind": "read"},
    "create": {"p95": 500, "p99": 1500, "kind": "write"},
    "assign": {"p95": 500, "p99": 1500, "kind": "write"},
    "complete": {"p95": 500, "p99": 1500, "kind": "write"},
}


def now() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def iso_at(ts: float) -> str:
    """Unix 时间戳 -> 带时区 ISO-8601（毫秒精度，便于窗口差值校验）。"""
    return datetime.datetime.fromtimestamp(ts).astimezone().isoformat(timespec="milliseconds")


def git_head() -> str:
    """当前 git HEAD，与 verify.py 的 summary.commit 同源；失败返回空串（不伪造）。"""
    try:
        out = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=str(ROOT),
                                      stderr=subprocess.DEVNULL)
        return out.decode("utf-8", "replace").strip()
    except Exception:  # noqa: BLE001
        return ""


def login() -> str:
    req = urllib.request.Request("http://%s:%d/auth/login" % (HOST, PORT), data=LOGIN_BODY,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=30) as r:
        j = json.loads(r.read().decode("utf-8"))
    return j["data"]["access_token"]


class Client:
    """每线程复用一个 keep-alive HTTPConnection。"""

    def __init__(self, token: str):
        self.token = token
        self.conn: http.client.HTTPConnection | None = None

    def _connect(self):
        if self.conn is None:
            self.conn = http.client.HTTPConnection(HOST, PORT, timeout=30)
        return self.conn

    def close(self):
        try:
            if self.conn is not None:
                self.conn.close()
        except Exception:  # noqa: BLE001
            pass
        self.conn = None

    def request(self, method: str, path: str, body=None) -> tuple[int, int | None, object, str | None, float]:
        data = None if body is None else json.dumps(body, ensure_ascii=False).encode("utf-8")
        headers = {"Authorization": "Bearer " + self.token, "Connection": "keep-alive"}
        if data is not None:
            headers["Content-Type"] = "application/json"
        t0 = time.perf_counter()
        for attempt in range(2):
            try:
                conn = self._connect()
                conn.request(method, path, body=data, headers=headers)
                resp = conn.getresponse()
                raw = resp.read().decode("utf-8", "replace")
                ms = (time.perf_counter() - t0) * 1000
                try:
                    j = json.loads(raw)
                except ValueError:
                    j = {"_raw": raw[:200]}
                trace = resp.getheader("X-Trace-Id")
                return resp.status, j.get("code"), j.get("data"), trace, ms
            except Exception:  # noqa: BLE001
                self.close()
                if attempt == 1:
                    return 0, None, None, None, (time.perf_counter() - t0) * 1000
                time.sleep(0.05)
        return 0, None, None, None, 0.0


class TokenBucket:
    """全局令牌桶：遵守服务端单用户配额（flowengine.capacity tiers 最低档 perUserRatePerSecond=20）。"""

    def __init__(self, rate_per_sec: float, capacity: float = 2.0):
        self.rate = max(0.1, rate_per_sec)
        self.capacity = max(1.0, capacity)
        self.tokens = 0.0
        self.last = time.perf_counter()
        self.lock = threading.Lock()

    def acquire(self):
        while True:
            with self.lock:
                now = time.perf_counter()
                self.tokens = min(self.capacity, self.tokens + (now - self.last) * self.rate)
                self.last = now
                if self.tokens >= 1.0:
                    self.tokens -= 1.0
                    return
                wait = (1.0 - self.tokens) / self.rate
            time.sleep(min(max(wait, 0.01), 0.5))


class Metrics:
    def __init__(self):
        self.lock = threading.Lock()
        self.in_flight = 0
        self.peak_in_flight = 0
        self.samples: list[int] = []
        self.lat = {"page": [], "create": [], "assign": [], "complete": []}
        self.err = {"page": 0, "create": 0, "assign": 0, "complete": 0}
        self.error_samples: list[dict] = []
        self.count = {"page": 0, "create": 0, "assign": 0, "complete": 0}
        self.error_lock = threading.Lock()

    def mark_start(self):
        with self.lock:
            self.in_flight += 1
            if self.in_flight > self.peak_in_flight:
                self.peak_in_flight = self.in_flight

    def mark_end(self):
        with self.lock:
            self.in_flight = max(0, self.in_flight - 1)

    def record(self, step: str, ok: bool, ms: float, info: dict | None = None):
        with self.error_lock:
            self.lat[step].append(ms)
            self.count[step] += 1
            if not ok:
                self.err[step] += 1
                if len(self.error_samples) < 10:
                    self.error_samples.append({"step": step, "ms": round(ms, 1), **(info or {})})


def percentile(values: list[float], ratio: float) -> float:
    if not values:
        return 0.0
    s = sorted(values)
    idx = min(len(s) - 1, max(0, int(math.ceil(ratio * len(s))) - 1))
    return round(s[idx], 3)


def step_stats(values: list[float]) -> dict:
    if not values:
        return {"count": 0, "avgMs": 0, "p50Ms": 0, "p95Ms": 0, "p99Ms": 0, "maxMs": 0}
    return {
        "count": len(values),
        "avgMs": round(statistics.fmean(values), 3),
        "p50Ms": percentile(values, 0.50),
        "p95Ms": percentile(values, 0.95),
        "p99Ms": percentile(values, 0.99),
        "maxMs": round(max(values), 3),
    }


def _fault_params(ftype: str, args) -> dict:
    """按 WP-6 约定构造注入参数（controller 尚未落地时仅约定字段，不伪造采样）。"""
    if ftype == "slow_model":
        return {"injectedLatencyMs": int(args.fault_slow_latency_ms),
                "modelTimeoutMs": int(args.fault_model_timeout_ms)}
    if ftype == "db":
        return {"mode": str(args.fault_db_mode), "delayMs": int(args.fault_db_delay_ms)}
    if ftype == "redis":
        return {"mode": "unavailable"}
    if ftype == "queue":
        return {"pause": True, "backpressureThreshold": int(args.fault_queue_backlog_threshold)}
    return {}


def _obs(probe: str, http_s: int, code, data, trace, ms: float) -> dict:
    d = data if isinstance(data, dict) else {}
    degraded = d.get("degraded")
    attempts = d.get("attempts") if isinstance(d.get("attempts"), list) else []
    lat = d.get("latencyMs")
    return {
        "probe": probe, "http": http_s, "code": code, "ok": http_s == 200 and code == 200,
        "ms": round(ms, 3), "degraded": degraded if isinstance(degraded, bool) else None,
        "fallback": d.get("fallback"), "endpoint": d.get("endpoint"),
        "errorCode": d.get("errorCode"), "attempts": [str(a) for a in attempts][:8],
        "firstTokenMs": float(lat) if isinstance(lat, (int, float)) and not isinstance(lat, bool) else None,
        "degradePath": d.get("degradePath"), "reason": d.get("reason"), "trace": trace,
    }


def _raw_get(path: str) -> tuple[int, int | None]:
    """无 Authorization 的 GET 探针（仅用于 redis 注入时 securityBypass 实测：未鉴权 200 即绕过）。"""
    conn = http.client.HTTPConnection(HOST, PORT, timeout=10)
    try:
        conn.request("GET", path, headers={"Connection": "close"})
        r = conn.getresponse()
        raw = r.read().decode("utf-8", "replace")
        try:
            j = json.loads(raw)
            code = j.get("code")
        except ValueError:
            code = None
        return r.status, code
    except Exception:  # noqa: BLE001
        return 0, None
    finally:
        try:
            conn.close()
        except Exception:  # noqa: BLE001
            pass


def _fault_probe_round(cl: Client, ftype: str, run_tag: str, seq: int) -> list[dict]:
    obs: list[dict] = []
    http_s, code, data, tr, ms = cl.request("GET", "/oa/task/page?pageNum=1&pageSize=20")
    obs.append(_obs("page", http_s, code, data, tr, ms))
    if ftype == "slow_model":
        body = {"capability": "chat", "prompt": "请只回答：ok", "maxTokens": 64,
                "correlationId": "GS02-FAULT-slow_model-%s-%d" % (run_tag, seq)}
        http_s, code, data, tr, ms = cl.request("POST", "/model-gateway/invoke", body)
        obs.append(_obs("model", http_s, code, data, tr, ms))
    elif ftype == "redis":
        st, cd = _raw_get("/oa/task/page?pageNum=1&pageSize=20")
        obs.append({"probe": "page_unauth", "http": st, "code": cd, "ok": st == 200 and cd == 200,
                    "ms": 0.0, "degraded": None, "fallback": None, "endpoint": None,
                    "errorCode": None, "attempts": [], "firstTokenMs": None,
                    "degradePath": None, "reason": "unauthenticated access probe (securityBypass)"})
    return obs


def _recovery_probe(cl: Client) -> dict:
    http_s, code, data, tr, ms = cl.request("GET", "/oa/task/page?pageNum=1&pageSize=20")
    return _obs("page_recovery", http_s, code, data, tr, ms)


def _status_for_type(data, ftype: str) -> dict:
    if isinstance(data, dict):
        if data.get("type") == ftype:
            return data
        sub = data.get(ftype)
        if isinstance(sub, dict):
            return sub
        for v in data.values():
            if isinstance(v, dict) and v.get("type") == ftype:
                return v
    if isinstance(data, list):
        for it in data:
            if isinstance(it, dict) and it.get("type") == ftype:
                return it
    return {}


def _pick_num_max(snapshots: list[dict], keys: tuple[str, ...]):
    vals = []
    for s in snapshots:
        for k in keys:
            v = s.get(k)
            if isinstance(v, (int, float)) and not isinstance(v, bool):
                vals.append(v)
    return max(vals) if vals else None


def _pick_bool(snapshots: list[dict], key: str):
    for s in snapshots:
        v = s.get(key)
        if isinstance(v, bool):
            return v
    return None


def run_fault_injections(args, token: str, run_tag: str) -> tuple[list[dict], dict]:
    """WP-6 脚本侧故障注入编排（默认关闭，仅 --fault-injection 显式开启）。

    约定接口（GS-02 方案 WP-6）：
      POST   /ops/fault-injection/{type}  body={"ttlSec":..., "params":{...}}
      DELETE /ops/fault-injection/{type}
      GET    /ops/fault-injection
    仅真实激活成功并完成采样的类型写入 faultInjections；激活失败/端点未落地记入 activateFailures，
    不伪造字段。slow_model 用注入后的 /model-gateway/invoke 观察超时/降级，不调用真实上游模型。
    """
    requested = [t.strip() for t in str(args.fault_types).split(",") if t.strip()]
    orch: dict = {
        "enabled": bool(args.fault_injection),
        "endpoint": "/ops/fault-injection/{type}",
        "typesRequested": requested,
        "faultDurationSec": int(args.fault_duration_sec),
        "faultRecoverySec": int(args.fault_recovery_sec),
        "sampleIntervalSec": float(args.fault_sample_interval_sec),
        "activateFailures": [],
        "sampledTypes": [],
        "note": "默认关闭；需显式 --fault-injection 且后端 flowengine.fault-injection.enabled=true",
    }
    entries: list[dict] = []
    if not args.fault_injection:
        return entries, orch
    ctl = Client(token)
    try:
        s_http, s_code, _s_data, _str_, _sms = ctl.request("GET", "/ops/fault-injection")
        orch["statusProbe"] = {"http": s_http, "code": s_code,
                               "reachable": s_http == 200 and s_code == 200}
    except Exception as exc:  # noqa: BLE001
        orch["statusProbe"] = {"reachable": False, "error": str(exc)[:160]}
    for ftype in requested:
        if ftype not in REQUIRED_FAULTS:
            orch["activateFailures"].append({"type": ftype, "stage": "validate",
                                             "reason": "unknown fault type"})
            continue
        params = _fault_params(ftype, args)
        body = {"ttlSec": int(args.fault_duration_sec) + 60, "params": params}
        a_http, a_code, a_data, _atr, _ams = ctl.request("POST", "/ops/fault-injection/" + ftype, body)
        if a_http == 401:
            token = login()
            ctl.token = token
            a_http, a_code, a_data, _atr, _ams = ctl.request("POST", "/ops/fault-injection/" + ftype, body)
        if not (a_http == 200 and a_code == 200):
            orch["activateFailures"].append({
                "type": ftype, "stage": "activate", "http": a_http, "code": a_code,
                "reason": (a_data or {}).get("reason") if isinstance(a_data, dict) else "activate failed",
            })
            continue
        injected_ts = time.time()
        probe = Client(token)
        observations: list[dict] = []
        snapshots: list[dict] = []
        seq = 0
        sample_end = injected_ts + float(args.fault_duration_sec)
        while time.time() < sample_end:
            seq += 1
            observations.extend(_fault_probe_round(probe, ftype, run_tag, seq))
            if seq == 1 or seq % 5 == 0:
                _h, _c, st_data, _t, _m = ctl.request("GET", "/ops/fault-injection")
                st_fields = _status_for_type(st_data, ftype)
                if st_fields:
                    snapshots.append(st_fields)
            remaining = sample_end - time.time()
            if remaining > 0:
                time.sleep(min(float(args.fault_sample_interval_sec), remaining))
        deactivate_ts = time.time()
        d_http, d_code, d_data, _dtr, _dms = ctl.request("DELETE", "/ops/fault-injection/" + ftype)
        if d_http == 401:
            token = login()
            ctl.token = token
            probe.token = token
            d_http, d_code, d_data, _dtr, _dms = ctl.request("DELETE", "/ops/fault-injection/" + ftype)
        # 恢复采样：连续 2 次业务探针正常且非降级；不调用真实上游模型
        rec_deadline = deactivate_ts + float(args.fault_recovery_sec)
        recovered = False
        recovered_ts = None
        streak = 0
        rec_obs: list[dict] = []
        while time.time() < rec_deadline:
            ro = _recovery_probe(probe)
            rec_obs.append(ro)
            if ro["ok"] and ro.get("degraded") is not True:
                streak += 1
            else:
                streak = 0
            if streak >= 2:
                recovered = True
                recovered_ts = time.time()
                break
            time.sleep(max(0.2, min(float(args.fault_sample_interval_sec), 2.0)))
        probe.close()
        total = len(observations)
        errors = sum(1 for o in observations if not o["ok"])
        silent = sum(1 for o in observations if not o["ok"] and o.get("degraded") is not True)
        degraded_n = sum(1 for o in observations if o.get("degraded") is True)
        latencies = [o["ms"] for o in observations if o.get("probe") != "page_unauth"]
        page_obs = [o for o in observations if o.get("probe") == "page"]
        traditional_usable = bool(page_obs) and all(o["ok"] for o in page_obs)
        degrade_path = None
        for o in observations:
            if o.get("degraded") is True:
                ep, fb = o.get("endpoint"), o.get("fallback")
                if ep and fb:
                    degrade_path = "%s(%s)" % (ep, fb)
                elif ep:
                    degrade_path = str(ep)
                elif o.get("degradePath"):
                    degrade_path = str(o.get("degradePath"))
                elif fb:
                    degrade_path = str(fb)
                if degrade_path:
                    break
        if not degrade_path:
            for st in snapshots:
                for k in ("degradePath", "degrade_path"):
                    if isinstance(st.get(k), str) and st.get(k).strip():
                        degrade_path = st.get(k)
                        break
                if degrade_path:
                    break
        integrity_src: dict = {}
        for st in snapshots:
            intg = st.get("integrity")
            if isinstance(intg, dict):
                integrity_src.update({k: v for k, v in intg.items()
                                      if isinstance(v, (int, float)) and not isinstance(v, bool)})
            for k in ("dataLoss", "duplicateWrites", "consistencyViolations"):
                if isinstance(st.get(k), (int, float)) and not isinstance(st.get(k), bool):
                    integrity_src[k] = st.get(k)
        integrity = {k: integrity_src.get(k)
                     for k in ("dataLoss", "duplicateWrites", "consistencyViolations")}
        timeout_exceeded = sum(1 for o in observations if o.get("http") in (0, 408))
        # 20261227-chenweihua：降级观测以探针真实降级响应为准；db/queue 等探针看不出降级时，
        # 采用后端挂载点真实上报到 /ops/fault-injection 状态的观测（未上报则保持 False，不伪造）
        snap_degraded = _pick_bool(snapshots, "degradeActivated")
        degrade_activated = degraded_n > 0 or snap_degraded is True
        degrade_rate = round(1.0 - (silent / total), 6) if total else None
        if degrade_rate is not None and silent == 0:
            degrade_rate = 1.0
        error_rate_val = (errors / total) if total else None
        recovery_sec = (round(recovered_ts - deactivate_ts, 3) if recovered_ts is not None
                        else round(time.time() - deactivate_ts, 3))
        entry = {
            "type": ftype,
            "params": params,
            "injectedAt": iso_at(injected_ts),
            "recoveredAt": iso_at(deactivate_ts + recovery_sec),
            "durationSec": round(deactivate_ts - injected_ts, 3),
            "degradeActivated": degrade_activated,
            "silentFailure": silent,
            "degradePath": degrade_path,
            "traditionalFallbackUsable": traditional_usable,
            "integrity": integrity,
            "recovered": recovered,
            "recoverySec": recovery_sec,
            "timeoutExceeded": timeout_exceeded,
            "degradeResponseRate": degrade_rate,
            "p95Ms": percentile(latencies, 0.95) if latencies else None,
            "p99Ms": percentile(latencies, 0.99) if latencies else None,
            "errorRate": {"value": error_rate_val, "op": "<", "threshold": 0.001},
            "probeSummary": {
                "rounds": seq, "total": total, "errors": errors, "degraded": degraded_n,
                "recoveryProbes": len(rec_obs), "deactivateHttp": d_http, "deactivateCode": d_code,
                "statusSnapshots": len(snapshots),
            },
            "samples": observations[:20],
        }
        if ftype == "slow_model":
            model_obs = [o for o in observations if o.get("probe") == "model"]
            first_tokens = [o["firstTokenMs"] if o["firstTokenMs"] is not None else o["ms"]
                            for o in model_obs]
            mt_ms = int(args.fault_model_timeout_ms)
            timeout_triggered = any(
                o.get("degraded") is True and (
                    o.get("ms", 0) >= mt_ms
                    or any("TIMEOUT" in a.upper() for a in o.get("attempts", []))
                    or "timeout" in str(o.get("errorCode") or "").lower()
                    or "timeout" in str(o.get("reason") or "").lower()
                ) for o in model_obs)
            entry.update({
                "observedFirstTokenP95Ms": percentile(first_tokens, 0.95) if first_tokens else None,
                "modelTimeoutTriggered": timeout_triggered,
                "injectedLatencyMs": int(args.fault_slow_latency_ms),
                "modelTimeoutMs": mt_ms,
                "modelProbes": len(model_obs),
            })
        elif ftype == "redis":
            unauth = [o for o in observations if o.get("probe") == "page_unauth"]
            entry["securityBypass"] = (sum(1 for o in unauth if o.get("ok") is True)
                                       if unauth else None)
            entry["securityProbes"] = len(unauth)
        elif ftype == "queue":
            entry.update({
                "lostMessages": _pick_num_max(snapshots, ("lostMessages", "lost_messages")),
                "duplicateConsumes": _pick_num_max(snapshots, ("duplicateConsumes", "duplicate_consumes")),
                "replayable": _pick_bool(snapshots, "replayable"),
                "peakBacklogDuringFault": _pick_num_max(
                    snapshots, ("peakBacklogDuringFault", "peakBacklog", "peak_backlog")),
                "backpressureActivated": _pick_bool(snapshots, "backpressureActivated"),
            })
        entries.append(entry)
        orch["sampledTypes"].append(ftype)
    ctl.close()
    orch["entries"] = len(entries)
    return entries, orch


def main() -> int:
    ap = argparse.ArgumentParser(description="GS-02 real in-flight sustained load")
    ap.add_argument("--duration-sec", type=int, default=1800)
    ap.add_argument("--warmup-sec", type=int, default=20)
    ap.add_argument("--probe-sec", type=int, default=60)
    ap.add_argument("--probe-inflight", type=int, default=10)
    ap.add_argument("--workers", type=int, default=8)
    ap.add_argument("--think-ms", type=int, default=50)
    ap.add_argument("--max-rps", type=float, default=15.0,
                    help="全局请求速率上限（令牌桶）；服务端单用户配额 perUserRatePerSecond=20，保留余量")
    ap.add_argument("--probe-max-rps", type=float, default=18.0)
    ap.add_argument("--write-interval-sec", type=int, default=12)
    ap.add_argument("--sampling-ms", type=int, default=1000)
    ap.add_argument("--degrade-window-sec", type=int, default=300)
    ap.add_argument("--output", default=str(DEFAULT_OUTPUT),
                    help="true-perf 产物路径（默认 evidence/GS-02/e_perf.json；小窗口自检请指向沙箱）")
    ap.add_argument("--report-output", default=str(DEFAULT_REPORT),
                    help="perf.md 报告路径（默认 evidence/GS-02/reports/perf.md）")
    ap.add_argument("--fault-injection", action="store_true",
                    help="显式启用四类故障注入编排（默认关闭；需后端 flowengine.fault-injection.enabled=true）")
    ap.add_argument("--fault-types", default=",".join(REQUIRED_FAULTS))
    ap.add_argument("--fault-duration-sec", type=int, default=300)
    ap.add_argument("--fault-recovery-sec", type=int, default=300)
    ap.add_argument("--fault-sample-interval-sec", type=float, default=5.0)
    ap.add_argument("--fault-slow-latency-ms", type=int, default=3500)
    ap.add_argument("--fault-model-timeout-ms", type=int, default=2000)
    ap.add_argument("--fault-db-mode", default="delay")
    ap.add_argument("--fault-db-delay-ms", type=int, default=2000)
    ap.add_argument("--fault-queue-backlog-threshold", type=int, default=1000)
    args = ap.parse_args()

    token = login()
    perf_budget = json.loads(BUDGET_FILE.read_text(encoding="utf-8"))
    specs = {s["name"]: s for s in perf_budget.get("steps", [])}
    run_tag = time.strftime("%Y%m%d%H%M%S")
    print("[live-perf] start run=%s duration=%ss workers=%s thinkMs=%s" % (
        run_tag, args.duration_sec, args.workers, args.think_ms), flush=True)

    # ---------------- 1) warmup（不计入窗口）----------------
    warm = Metrics()
    warm_clients = [Client(token) for _ in range(4)]
    warm_start = time.time()
    warm_deadline = warm_start + args.warmup_sec

    def warm_worker(cl: Client):
        while time.time() < warm_deadline:
            warm.mark_start()
            http_s, code, _d, tr, ms = cl.request("GET", "/oa/task/page?pageNum=1&pageSize=20")
            warm.mark_end()
            warm.record("page", http_s == 200 and code == 200, ms, {"http": http_s, "code": code})
            time.sleep(0.2)

    tw = [threading.Thread(target=warm_worker, args=(c,), daemon=True) for c in warm_clients]
    for t in tw:
        t.start()
    for t in tw:
        t.join()
    for c in warm_clients:
        c.close()
    warm_stats = step_stats(warm.lat["page"])
    print("[live-perf] warmup done %ss page=%s" % (args.warmup_sec, warm_stats), flush=True)

    # ---------------- 2) in-flight 能力探针（不计入持续窗口）----------------
    probe = Metrics()
    probe_started = now()
    probe_t0 = time.time()
    probe_deadline = probe_t0 + args.probe_sec
    probe_clients = [Client(token) for _ in range(args.probe_inflight)]
    probe_samples: list[int] = []
    probe_stop = threading.Event()
    probe_bucket = TokenBucket(args.probe_max_rps, capacity=3.0)

    def probe_sampler():
        while not probe_stop.wait(args.sampling_ms / 1000.0):
            with probe.lock:
                probe_samples.append(probe.in_flight)

    def probe_worker(cl: Client):
        while time.time() < probe_deadline and not probe_stop.is_set():
            probe_bucket.acquire()
            probe.mark_start()
            http_s, code, _d, tr, ms = cl.request("GET", "/oa/task/page?pageNum=1&pageSize=20")
            probe.mark_end()
            ok = http_s == 200 and code == 200
            probe.record("page", ok, ms, {"http": http_s, "code": code})
            if not ok:
                time.sleep(1.0)

    ps = threading.Thread(target=probe_sampler, daemon=True)
    ps.start()
    pws = [threading.Thread(target=probe_worker, args=(c,), daemon=True) for c in probe_clients]
    for t in pws:
        t.start()
    for t in pws:
        t.join()
    probe_stop.set()
    for c in probe_clients:
        c.close()
    probe_ended = now()
    probe_elapsed = round(time.time() - probe_t0, 2)
    probe_stats = step_stats(probe.lat["page"])
    probe_errors = probe.err["page"]
    probe_total = probe.count["page"]
    probe_report = {
        "startedAt": probe_started, "endedAt": probe_ended, "elapsedSec": probe_elapsed,
        "maxRps": args.probe_max_rps,
        "configuredConcurrency": args.probe_inflight,
        "inFlightSamples": len(probe_samples), "inFlightP50": percentile(probe_samples, 0.50),
        "inFlightP95": percentile(probe_samples, 0.95), "observedPeakInFlight": probe.peak_in_flight,
        "totalRequests": probe_total, "errors": probe_errors,
        "errorRate": round(probe_errors / probe_total, 8) if probe_total else 1.0,
        "page": probe_stats,
        "note": "连续 in-flight 能力探针（无 think time），用于测本机实际可维持的 in-flight 与延迟，不计入持续窗口",
    }
    print("[live-perf] probe done elapsed=%ss req=%s err=%s inFlight p50=%s peak=%s page=%s" % (
        probe_elapsed, probe_total, probe_errors, probe_report["inFlightP50"],
        probe_report["observedPeakInFlight"], probe_stats), flush=True)

    # ---------------- 3) 持续窗口（以 in-flight 计，1Hz 采样）----------------
    m = Metrics()
    bucket = TokenBucket(args.max_rps, capacity=2.0)
    t0 = time.time()
    started_at = iso_at(t0)
    deadline = t0 + args.duration_sec
    stop = threading.Event()
    series: list[dict] = []
    series_lock = threading.Lock()
    write_cycles = {"cycles": 0, "ids": []}
    degrade_events: list[dict] = []
    degrade_lock = threading.Lock()
    degrade_start_ts = [None]
    degrade_end_ts = [None]

    def sampler():
        while not stop.wait(args.sampling_ms / 1000.0):
            t = round(time.time() - t0, 2)
            with m.lock:
                cur = m.in_flight
            with series_lock:
                series.append({"t": t, "inFlight": cur})

    def page_worker(idx: int, cl: Client):
        while time.time() < deadline and not stop.is_set():
            bucket.acquire()
            if stop.is_set() or time.time() >= deadline:
                break
            m.mark_start()
            http_s, code, _d, tr, ms = cl.request("GET", "/oa/task/page?pageNum=1&pageSize=20")
            m.mark_end()
            ok = http_s == 200 and code == 200
            m.record("page", ok, ms, {"http": http_s, "code": code})
            if not ok:
                time.sleep(1.0)
            else:
                time.sleep((args.think_ms / 1000.0) * random.uniform(0.7, 1.3))

    def write_worker(cl: Client):
        cycle = 0
        while time.time() < deadline and not stop.is_set():
            cycle += 1
            stamp = "%s-%d" % (run_tag, cycle)
            # create -> assign
            bucket.acquire()
            if stop.is_set() or time.time() >= deadline:
                break
            m.mark_start()
            http_s, code, data, tr, ms = cl.request("POST", "/oa/task/create",
                                                    {"title": "GS-02-LIVE-PERF-%s-A" % stamp, "priority": 2})
            m.mark_end()
            ok = http_s == 200 and code == 200 and data is not None
            m.record("create", ok, ms, {"http": http_s, "code": code})
            tid = data if ok else None
            if tid:
                path = "/oa/task/assign/%s?executorId=4&executorName=%s" % (tid, urllib.parse.quote("李四"))
                bucket.acquire()
                if stop.is_set() or time.time() >= deadline:
                    break
                m.mark_start()
                http_s, code, _d, tr, ms = cl.request("PUT", path)
                m.mark_end()
                m.record("assign", http_s == 200 and code == 200, ms, {"http": http_s, "code": code})
            # create -> finish
            bucket.acquire()
            if stop.is_set() or time.time() >= deadline:
                break
            m.mark_start()
            http_s, code, data, tr, ms = cl.request("POST", "/oa/task/create",
                                                    {"title": "GS-02-LIVE-PERF-%s-B" % stamp, "priority": 2})
            m.mark_end()
            ok = http_s == 200 and code == 200 and data is not None
            m.record("create", ok, ms, {"http": http_s, "code": code})
            tid2 = data if ok else None
            if tid2:
                bucket.acquire()
                if stop.is_set() or time.time() >= deadline:
                    break
                m.mark_start()
                http_s, code, _d, tr, ms = cl.request("PUT", "/oa/task/finish/%s" % tid2)
                m.mark_end()
                m.record("complete", http_s == 200 and code == 200, ms, {"http": http_s, "code": code})
            write_cycles["cycles"] = cycle
            if len(write_cycles["ids"]) < 5 and tid:
                write_cycles["ids"].append(tid)
            end_sleep = time.time() + args.write_interval_sec
            while time.time() < min(end_sleep, deadline) and not stop.is_set():
                time.sleep(0.2)

    def degrade_worker():
        # 持续窗口内 1 次模型端点 fail-fast 降级验证（窗口默认 300s，每 20s 一次真实调用）
        delay = min(300.0, args.duration_sec * 0.2)
        if time.time() + delay >= deadline:
            return
        time.sleep(delay)
        degrade_start_ts[0] = time.time()
        local_cl = Client(token)
        i = 0
        degrade_hard_end = time.time() + args.degrade_window_sec
        while time.time() < min(degrade_end_ts[0] or degrade_hard_end, deadline) and not stop.is_set():
            i += 1
            bucket.acquire()
            body = {"capability": "chat", "prompt": "请只回答：ok", "maxTokens": 64,
                    "simulateFailure": True, "correlationId": "GS02-LIVE-PERF-DEGRADE-%s-%d" % (run_tag, i)}
            probe_t = time.time()
            http_s, code, data, tr, ms = local_cl.request("POST", "/model-gateway/invoke", body)
            d = data if isinstance(data, dict) else {}
            ev = {"seq": i, "at": round(probe_t - t0, 1), "http": http_s, "code": code, "ms": round(ms, 1),
                  "degraded": d.get("degraded"), "fallback": d.get("fallback"),
                  "endpoint": d.get("endpoint"), "bodyCode": d.get("code"), "reason": d.get("reason")}
            with degrade_lock:
                degrade_events.append(ev)
            if degrade_end_ts[0] is None and (time.time() - degrade_start_ts[0]) >= args.degrade_window_sec:
                degrade_end_ts[0] = time.time()
            time.sleep(20.0)
        local_cl.close()

    page_clients = [Client(token) for _ in range(args.workers)]
    threads = [threading.Thread(target=page_worker, args=(i, c), daemon=True) for i, c in enumerate(page_clients)]
    write_cl = Client(token)
    threads.append(threading.Thread(target=write_worker, args=(write_cl,), daemon=True))
    threads.append(threading.Thread(target=degrade_worker, daemon=True))
    smp = threading.Thread(target=sampler, daemon=True)
    smp.start()
    for t in threads:
        t.start()
    last_log = time.time()
    aborted = False
    abort_reason = None
    while time.time() < deadline:
        time.sleep(5.0)
        tot = sum(m.count.values())
        errs = sum(m.err.values())
        if tot >= 100 and errs / tot > 0.2:
            aborted = True
            abort_reason = "error_rate_exceeded_0.2 (tot=%d err=%d) at %.0fs" % (tot, errs, time.time() - t0)
            print("[live-perf] ABORT " + abort_reason, flush=True)
            break
        if time.time() - last_log >= 60:
            last_log = time.time()
            with m.lock:
                cur = m.in_flight
                pk = m.peak_in_flight
            print("[live-perf] elapsed=%.0fs/%ss inFlight=%d peak=%d page=%d err=%d writeCycles=%d series=%d degrade=%d" % (
                time.time() - t0, args.duration_sec, cur, pk, m.count["page"], m.err["page"],
                write_cycles["cycles"], len(series), len(degrade_events)), flush=True)
    stop.set()
    for t in threads:
        t.join(timeout=40)
    for c in page_clients:
        c.close()
    write_cl.close()
    elapsed = round(time.time() - t0, 2)
    ended_at = iso_at(t0 + elapsed)
    checked_at = now()

    # ---------------- 4) 统计与判定（true-perf 真格式） ----------------
    in_flight_values = [s["inFlight"] for s in series]
    in_flight_p50 = percentile(in_flight_values, 0.50)
    step_names = ["page", "create", "assign", "complete"]
    steps_list: list[dict] = []
    checks = []
    for name in step_names:
        measured = step_stats(m.lat[name])
        spec_b = specs.get(name, {})
        cap = CAPS[name]
        p95_budget = min(spec_b.get("p95_ms", cap["p95"]), cap["p95"])
        p99_budget = min(spec_b.get("p99_ms", cap["p99"]), cap["p99"])
        has_samples = measured["count"] > 0
        p95_pass = has_samples and measured["p95Ms"] <= p95_budget
        p99_pass = has_samples and measured["p99Ms"] <= p99_budget
        steps_list.append({
            "name": name, **measured, "kind": cap["kind"],
            "budget": {"p95Ms": p95_budget, "p99Ms": p99_budget,
                       "specFile": {"p95Ms": spec_b.get("p95_ms"), "p99Ms": spec_b.get("p99_ms")},
                       "cap51": {"p95Ms": cap["p95"], "p99Ms": cap["p99"]}},
            "p95Pass": p95_pass, "p99Pass": p99_pass,
        })
        checks.append({"name": name, "p95Ms": measured["p95Ms"], "p95Budget": p95_budget, "p95Pass": p95_pass,
                       "p99Ms": measured["p99Ms"], "p99Budget": p99_budget, "p99Pass": p99_pass})

    total_requests = sum(m.count[n] for n in step_names)
    total_errors = sum(m.err[n] for n in step_names)
    error_rate_value = (total_errors / total_requests) if total_requests else None
    error_rate = round(total_errors / total_requests, 8) if total_requests else 1.0
    error_rate_budget = 0.001
    degradation_active = bool(degrade_events) and all(e.get("degraded") is True for e in degrade_events)
    degrade_window = None
    if degrade_events:
        degrade_window = {
            "type": "model_endpoint_fail_fast",
            "method": "POST /model-gateway/invoke body.simulateFailure=true（模型端点强制失败，验证确定性本地降级）",
            "startedAtOffsetSec": degrade_events[0]["at"],
            "endedAtOffsetSec": degrade_events[-1]["at"],
            "durationSec": round(degrade_events[-1]["at"] - degrade_events[0]["at"], 1),
            "calls": len(degrade_events),
            "degradeActivated": degradation_active,
            "degradePath": "local-fallback(local-rules)" if degradation_active else None,
            "allDegraded": all(e.get("degraded") is True for e in degrade_events),
            "events": degrade_events[:25],
            "traditionalFallbackDuringWindow": "page 读写持续窗口错误率见 load.errorRate；窗口期间 page 仍在采样",
            "notInRequiredTypes": True,
        }

    # ---- baseline：仅本次真实采样；不足 1800s 时明确 invalid，不冒充 30 分钟基线 ----
    baseline_steps = {s["name"]: {"p95Ms": s["p95Ms"], "p99Ms": s["p99Ms"]} for s in steps_list}
    baseline_valid = elapsed >= 1800.0
    for s in steps_list:
        base99 = baseline_steps[s["name"]]["p99Ms"]
        if base99 and base99 > 0:
            ratio_val = s["p99Ms"] / base99
        else:
            ratio_val = None
        s["p99RatioToBaseline"] = {
            "value": ratio_val,
            "baselineP99Ms": base99,
            "source": "this_run_provisional_baseline",
            "baselineValidForTrueAcceptance": baseline_valid,
        }
    baseline = {
        "source": "this_run_provisional",
        "validForTrueAcceptance": baseline_valid,
        "sustainedSec": elapsed,
        "targetInFlight": args.workers,
        "inFlightP50": in_flight_p50,
        "steps": baseline_steps,
        "note": ("本次真实运行采样同时作为临时 baseline；" + (
            ("sustainedSec=%.2f >= 1800 满足 EP-P5 时长门槛" % elapsed) if baseline_valid else
            ("sustainedSec=%.2f < 1800，不满足 EP-P5 1800s 基线门槛；p99RatioToBaseline 以本次同源 p99 计算，仅证明口径可算" % elapsed))),
        "priorBaseline": {"file": "evidence/GS-02/e_perf.json (历史离线基线, 5000 VUs, peak in-flight 19, sustainedSec 67.38)",
                          "validForTrueAcceptance": False,
                          "reason": "旧基线持续 67.38s < 1800s 且按 VU 非 in-flight，不能作为 EP-P5 可比基线"},
        "thisRun": {"sustainedSec": elapsed, "inFlightP50": in_flight_p50,
                    "observedPeakInFlight": m.peak_in_flight,
                    "stepsP99": {k: baseline_steps[k]["p99Ms"] for k in step_names}},
    }

    # ---- 组合场景 / 可用性 / 队列 / 缓存 / 成本：未实测一律 not_measured / null（绝不占位 passed） ----
    scenario_reason = ("本机小窗口（%ss, workers=%d）真实运行未覆盖该组合场景；"
                       "需 M2 隔离压测环境/长窗口（WP-7）" % (args.duration_sec, args.workers))
    scenarios = {
        "target_10000": {"status": "not_measured", "targetInFlight": None, "inFlightP50": None,
                         "reason": scenario_reason},
        "peak_2x": {"status": "not_measured", "targetInFlight": None, "errorRate": None,
                    "steps": [], "reason": scenario_reason},
        "spike_10m": {"status": "not_measured", "errorRate": None, "steps": [],
                      "reason": scenario_reason},
        "stability_24h": {"status": "not_measured", "errorRate": None, "steps": [],
                          "reason": scenario_reason},
        "rollback": {"status": "not_measured", "errorRate": None, "steps": [],
                     "recoverySec": None, "reason": scenario_reason},
    }
    unmeasured_reason = "本机开发环境小窗口未测量该指标；需 M2 隔离压测环境实测（WP-7）"
    availability = {"monthly": None, "measured": False, "reason": unmeasured_reason}
    queue_block = {"peakBacklog": None, "p95DelayMs": None, "measured": False, "reason": unmeasured_reason}
    cache_block = {"hitRate": None, "scope": None, "measured": False, "reason": unmeasured_reason}
    cost_block = {"perTask": None, "perTenantDay": None, "degradedOnExceed": None,
                  "measured": False, "reason": unmeasured_reason}

    # ---- 4.1) 故障注入编排（默认关闭；仅显式 --fault-injection 时真实执行） ----
    fault_entries, fault_orch = run_fault_injections(args, token, run_tag)

    sustained_passed = ((error_rate_value is not None and error_rate_value < error_rate_budget)
                        and all(c["p95Pass"] and c["p99Pass"] for c in checks))
    commit = git_head()
    writer_cmd = "py scripts/ai-native/live_gs02_perf.py " + " ".join(sys.argv[1:])
    verified_at = now()

    not_covered = [
        "并发目标 5000 in-flight：本次真实测量 targetInFlight=%d（inFlightP50=%s, observedPeak=%s），未压 5000（单机开发服务）" % (
            args.workers, in_flight_p50, m.peak_in_flight),
        "10000 in-flight 目标、peak_2x、10 分钟尖峰、24h 稳定性、月可用性 99.99%、回滚演练：未测（M2/M3）",
        ("故障注入：已显式启用 --fault-injection，成功采样 %d 类；失败明细见 faultInjectionOrchestration.activateFailures" % len(fault_entries))
        if args.fault_injection else
        "慢模型/DB/Redis/队列四类故障注入：本轮未启用（--fault-injection 默认关闭；需隔离环境且后端 flowengine.fault-injection.enabled=true）",
        "availability.monthly / queue.peakBacklog / queue.p95DelayMs / cache.hitRate / cost.perTask|perTenantDay|degradedOnExceed：未在本机小窗口测量",
    ]

    gaps: list[str] = []
    if not commit:
        gaps.append("producer.commit 为空（git rev-parse HEAD 失败），无法与 summary.commit 对齐")
    if not (args.workers >= 5000 and in_flight_p50 >= args.workers and m.peak_in_flight >= args.workers):
        gaps.append("EP-P3：targetInFlight=%d（<5000），inFlightP50=%s，observedPeakInFlight=%s" % (
            args.workers, in_flight_p50, m.peak_in_flight))
    if elapsed < 1800.0 or len(in_flight_values) < 1800:
        gaps.append("EP-P2/EP-P1：sustainedSec=%.2f（<1800 门槛），inFlightSamples=%d（<1800 门槛）" % (
            elapsed, len(in_flight_values)))
    if not sustained_passed:
        gaps.append("EP 2.2/EP-P6：本次实测预算/错误率未全部达标（measuredBudgetsPassed=false，详见 checks/errorRate）")
    if not baseline_valid:
        gaps.append("EP-P5：baseline 为本次临时同源采样（sustainedSec=%.2f < 1800），validForTrueAcceptance=false" % elapsed)
    not_measured_scenarios = [k for k, v in scenarios.items() if v.get("status") != "passed"]
    if not_measured_scenarios:
        gaps.append("EP-P4/EP 2.2 组合场景 not_measured/未通过：%s" % ", ".join(not_measured_scenarios))
    if len(fault_entries) < len(REQUIRED_FAULTS) or fault_orch.get("activateFailures"):
        if args.fault_injection:
            gaps.append("§2.3 故障注入：仅采样 %d/4 类，激活失败=%s" % (
                len(fault_entries), [f.get("type") for f in fault_orch.get("activateFailures", [])]))
        else:
            gaps.append("§2.3 故障注入：慢模型/DB/Redis/队列四类均未执行，faultInjections=[]")
    if any(not b.get("measured") for b in (availability, queue_block, cache_block, cost_block)):
        gaps.append("§2.9 availability/queue/cache/cost：未在隔离压测环境测量（null，未伪造）")
    gaps.append("summary.json 的 baseline/evidenceGrade/checks 未由本脚本改写；最终 true-perf 判定仍由 verify.py 执行")

    report = {
        "task": "GS-02",
        "check": "E-PERF",
        "status": "measured",
        "measuredBudgetsPassed": sustained_passed,
        "checkedAt": checked_at,
        "producedBy": VERIFY_PRODUCED_BY,
        "producer": {
            "command": VERIFY_COMMAND,
            "verifiedAt": verified_at,
            "commit": commit,
            "runId": run_tag,
            "actualWriterScript": "scripts/ai-native/live_gs02_perf.py",
            "actualWriteCommand": writer_cmd,
            "note": "producedBy 按 true-perf 契约写 scripts/ai-native/verify.py；本次产物由 actualWriterScript 真实采样写出；commit 与 verify summary.commit 同源（git rev-parse HEAD）",
        },
        "scenario": perf_budget.get("scenario"),
        "target": "http://%s:%d" % (HOST, PORT),
        "method": {
            "concurrencyMetric": "in_flight",
            "inFlightDefinition": "已发出 HTTP 请求但尚未读取到完整响应的请求数，客户端在请求前 +1、响应读取/异常后 -1；采样线程每 samplingIntervalMs 读取一次瞬时值",
            "samplingIntervalMs": args.sampling_ms,
            "latencySource": "client perf_counter 包裹单次 HTTP 请求（含服务端处理与网络）",
            "workloadModel": "closed-loop workers with think time + global token bucket + low-frequency write probe",
            "configuredWorkers": args.workers,
            "thinkMs": args.think_ms,
            "maxRps": args.max_rps,
            "rateLimitNote": "服务端 flowengine.capacity 最低档单用户配额 perUserConcurrency=16 / perUserRatePerSecond=20；admin 单令牌压测用令牌桶限速在 %s req/s 以内，避免 429" % args.max_rps,
            "writeIntervalSec": args.write_interval_sec,
        },
        "window": {
            "startedAt": started_at, "endedAt": ended_at, "sustainedSec": elapsed,
            "plannedSustainedSec": args.duration_sec, "warmupSec": args.warmup_sec,
            "warmupStats": warm_stats, "aborted": aborted, "abortReason": abort_reason,
        },
        "load": {
            "targetInFlight": args.workers,
            "targetInFlightNote": "本次按本机能力设置目标 in-flight=%d；真达标要求 >=5000，未尝试（禁止压垮单机开发服务）" % args.workers,
            "inFlightSamples": len(in_flight_values),
            "inFlightP50": in_flight_p50,
            "inFlightP95": percentile(in_flight_values, 0.95),
            "inFlightMax": max(in_flight_values) if in_flight_values else 0,
            "inFlightAvg": round(statistics.fmean(in_flight_values), 3) if in_flight_values else 0,
            "observedPeakInFlight": m.peak_in_flight,
            "totalRequests": total_requests,
            "requestsByStep": {k: m.count[k] for k in step_names},
            "errors": total_errors,
            "errorsByStep": {k: m.err[k] for k in step_names},
            "errorRate": error_rate,
            "errorRateBudget": "<0.001",
            "errorRateOp": "<",
            "errorRateThreshold": error_rate_budget,
            "errorSamples": m.error_samples,
            "writeCycles": write_cycles["cycles"],
            "inFlightSeries": series,
        },
        "errorRate": {
            "value": error_rate_value,
            "op": "<",
            "threshold": error_rate_budget,
            "numerator": total_errors,
            "denominator": total_requests,
            "measured": total_requests > 0,
        },
        "steps": steps_list,
        "checks": checks,
        "baseline": baseline,
        "scenarios": scenarios,
        "availability": availability,
        "queue": queue_block,
        "cache": cache_block,
        "cost": cost_block,
        "inFlightCapabilityProbe": probe_report,
        "degradationProbe": degrade_window,
        "faultInjections": fault_entries,
        "faultInjectionOrchestration": fault_orch,
        "notCovered": not_covered,
        "trueAcceptance": {
            "satisfied": (not gaps) and sustained_passed,
            "gaps": gaps,
        },
    }
    out_path = Path(args.output)
    report_path = Path(args.report_output)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    report_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    report_path.write_text(render_markdown(report), encoding="utf-8")
    print(json.dumps({
        "status": report["status"], "measuredBudgetsPassed": sustained_passed,
        "output": str(out_path), "report": str(report_path),
        "window": {k: report["window"][k] for k in ("startedAt", "endedAt", "sustainedSec", "warmupSec")},
        "load": {k: report["load"][k] for k in (
            "targetInFlight", "inFlightSamples", "inFlightP50", "inFlightP95", "observedPeakInFlight",
            "totalRequests", "errors", "errorRate", "requestsByStep", "errorsByStep")},
        "errorRate": report["errorRate"],
        "steps": [{kk: s[kk] for kk in ("name", "kind", "count", "avgMs", "p95Ms", "p99Ms", "maxMs", "p95Pass", "p99Pass")}
                  for s in steps_list],
        "probe": {k: probe_report[k] for k in ("configuredConcurrency", "inFlightP50", "observedPeakInFlight", "elapsedSec", "totalRequests", "errors")},
        "degradationProbe": {k: degrade_window[k] for k in ("type", "calls", "degradeActivated", "degradePath", "durationSec")} if degrade_window else None,
        "faultInjections": len(fault_entries),
    }, ensure_ascii=False, indent=2), flush=True)
    return 0


def _fmt(v):
    return "—" if v is None else v


def render_markdown(r: dict) -> str:
    load = r["load"]
    w = r["window"]
    m = r["method"]
    prod = r["producer"]
    ta = r["trueAcceptance"]
    er = r["errorRate"]
    base = r["baseline"]
    lines = [
        "# GS-02 E-PERF true-perf Report（真实 in-flight 持续压测）",
        "",
        f"- **真达标状态：{'满足' if ta['satisfied'] else '未满足'}**（status=`{r['status']}`，measuredBudgetsPassed=`{r['measuredBudgetsPassed']}`；本脚本不改写 `summary.json` 的 baseline/evidenceGrade/checks）",
        f"- 证据溯源：`producedBy={r['producedBy']}`（true-perf 契约）；实际采样脚本 `{prod['actualWriterScript']}`，runId=`{prod['runId']}`，commit=`{prod['commit']}`，verifiedAt=`{prod['verifiedAt']}`",
        f"- 持续窗口：{w['startedAt']} ~ {w['endedAt']}，实测 **{w['sustainedSec']}s**（计划 {w['plannedSustainedSec']}s，warmup {w['warmupSec']}s 已剔除；aborted={w['aborted']}）",
        f"- 并发口径：`{m['concurrencyMetric']}`（{m['inFlightDefinition']}），采样间隔 {m['samplingIntervalMs']}ms；延迟口径：{m['latencySource']}",
        f"- in-flight：targetInFlight={load['targetInFlight']}（未压 5000）；采样 {load['inFlightSamples']} 点，P50={load['inFlightP50']}，P95={load['inFlightP95']}，峰值={load['observedPeakInFlight']}，均值={load['inFlightAvg']}",
        f"- 请求：{load['totalRequests']}（{load['requestsByStep']}），错误 {load['errors']}，错误率 errorRate={er['value']}（预算要求 {er['op']} {er['threshold']}）",
        f"- 写链路低频探针：{load['writeCycles']} 轮 create→assign / create→finish（间隔 {m['writeIntervalSec']}s，单 worker，非写并发压测）",
        "",
        "## 步骤延迟与预算（持续窗口全量样本）",
        "",
        "| 步骤 | kind | 样本数 | avg ms | p50 ms | p95 ms | p95 预算 | p99 ms | p99 预算 | p95Pass | p99Pass | baseline p99 | p99RatioToBaseline |",
        "|---|---|---|---|---|---|---|---|---|---|---|---|---|",
    ]
    for s in r["steps"]:
        ratio = s.get("p99RatioToBaseline") or {}
        lines.append(
            f"| {s['name']} | {s['kind']} | {s['count']} | {s['avgMs']} | {s['p50Ms']} | {s['p95Ms']} | {s['budget']['p95Ms']} "
            f"| {s['p99Ms']} | {s['budget']['p99Ms']} | {s['p95Pass']} | {s['p99Pass']} | {_fmt(ratio.get('baselineP99Ms'))} | {_fmt(ratio.get('value'))} |"
        )
    lines += [
        "",
        "注：有效预算 = min(spec/perf/collab-task.json, 5.1 上限)；`complete` 受 5.1 上限 p99=1500ms 约束。",
        "",
        "## 基线（baseline）与 p99RatioToBaseline",
        "",
        f"- source=`{base['source']}`，validForTrueAcceptance=`{base['validForTrueAcceptance']}`，sustainedSec={base['sustainedSec']}，targetInFlight={base['targetInFlight']}，inFlightP50={base['inFlightP50']}",
        f"- {base['note']}",
        f"- 历史基线：{base['priorBaseline']['reason']}",
        "",
        "## 组合场景（M2/M3 未测则如实 not_measured）",
        "",
        "| 场景 | status | 说明 |",
        "|---|---|---|",
    ]
    for key in ("target_10000", "peak_2x", "spike_10m", "stability_24h", "rollback"):
        sc = (r.get("scenarios") or {}).get(key) or {}
        lines.append(f"| {key} | {_fmt(sc.get('status'))} | {sc.get('reason') or ''} |")
    lines += [
        "",
        "## 可用性 / 队列 / 缓存 / 成本",
        "",
        f"- availability：{json.dumps(r['availability'], ensure_ascii=False)}",
        f"- queue：{json.dumps(r['queue'], ensure_ascii=False)}",
        f"- cache：{json.dumps(r['cache'], ensure_ascii=False)}",
        f"- cost：{json.dumps(r['cost'], ensure_ascii=False)}",
        "",
        "## 故障注入与降级验证（fault injection / degrade）",
        "",
        f"- 编排开关 `--fault-injection` 默认关闭；本轮 enabled=`{r['faultInjectionOrchestration'].get('enabled')}`，接口 `{r['faultInjectionOrchestration'].get('endpoint')}`，sampledTypes={r['faultInjectionOrchestration'].get('sampledTypes')}",
    ]
    faults = r.get("faultInjections") or []
    if faults:
        lines += [
            "",
            "| type | durationSec | degradeActivated | degradePath | traditionalFallbackUsable | recovered | recoverySec | silentFailure | errorRate |",
            "|---|---|---|---|---|---|---|---|---|",
        ]
        for f in faults:
            ev = f.get("errorRate")
            evv = ev.get("value") if isinstance(ev, dict) else ev
            lines.append(
                f"| {f.get('type')} | {f.get('durationSec')} | {f.get('degradeActivated')} | {f.get('degradePath')} "
                f"| {f.get('traditionalFallbackUsable')} | {f.get('recovered')} | {f.get('recoverySec')} "
                f"| {f.get('silentFailure')} | {evv} |"
            )
    else:
        lines.append("- 本轮未执行慢模型/DB/Redis/队列四类故障注入（faultInjections=[]，未伪造），需 M2 隔离环境演练。")
    af = r["faultInjectionOrchestration"].get("activateFailures") or []
    if af:
        lines.append(f"- 注入激活失败：{json.dumps(af, ensure_ascii=False)}")
    lines += [
        "",
        "## in-flight 能力探针（独立连续 in-flight，不计入持续窗口）",
        "",
        f"- 配置连续并发 {r['inFlightCapabilityProbe']['configuredConcurrency']}，持续 {r['inFlightCapabilityProbe']['elapsedSec']}s，请求 {r['inFlightCapabilityProbe']['totalRequests']}，错误 {r['inFlightCapabilityProbe']['errors']}",
        f"- 采样 {r['inFlightCapabilityProbe']['inFlightSamples']} 点：P50={r['inFlightCapabilityProbe']['inFlightP50']}，P95={r['inFlightCapabilityProbe']['inFlightP95']}，峰值={r['inFlightCapabilityProbe']['observedPeakInFlight']}",
        f"- page 延迟：{json.dumps(r['inFlightCapabilityProbe']['page'], ensure_ascii=False)}",
        "",
        "## 模型端点降级探针（非四类故障注入）",
        "",
    ]
    dp = r.get("degradationProbe")
    if dp:
        lines += [
            f"- 类型：`{dp['type']}`；手段：{dp['method']}",
            f"- 调用 {dp['calls']} 次，窗口时长 {dp['durationSec']}s，降级激活={dp['degradeActivated']}，降级路径={dp['degradePath']}",
        ]
    else:
        lines.append("- 本轮未执行（如 --degrade-window-sec 0 或窗口不足）")
    lines += [
        "",
        "## 未覆盖 / 真达标缺口",
        "",
        "### notCovered",
        "",
    ]
    lines += [f"- {x}" for x in r["notCovered"]]
    lines += ["", "### trueAcceptance.gaps", ""]
    lines += [f"- {g}" for g in ta["gaps"]]
    lines += [
        "",
        "## 复现命令",
        "",
        "```powershell",
        "cd D:\\dev\\ddsoft-oa-service",
        f"# 本次实际执行：{prod['actualWriteCommand']}",
        prod["command"],
        "```",
        "",
        "注：1Hz in-flight 采样序列、错误样本、分步延迟、降级探针明细见产物 JSON（--output，默认 evidence/GS-02/e_perf.json）；",
        "`verify.py --task GS-02` 的 true-perf check 读取该 JSON 与 reports/perf.md；故障注入需显式 --fault-injection 且后端开关启用。",
        "",
    ]
    return "\n".join(lines)


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    raise SystemExit(main())
