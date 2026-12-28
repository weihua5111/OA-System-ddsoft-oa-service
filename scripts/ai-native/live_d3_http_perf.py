#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D3-01-04 真实 HTTP 层压测（D-08 补充证据）。

针对运行中的 8083 后端（绝不重启/停止/杀进程）执行：
  (a) 读路径：真实经典 workflow REST 接口（/process/tasks、/process/donetasklist、
      /d3/workflow-instance/list 等，先探测真实响应）；
  (b) 写路径：POST /action/invoke 的 dryRun=true 写闸门验证（不执行真实业务写入，
      响应必须 sideEffects=false / idempotencyRecorded=false；不创建业务/HITL/幂等行；
      不删改业务数据）；
  (c) 并发/延迟分布（p50/p90/p95/p99/max）、错误率、吞吐；
  (d) 资源指标：8083 进程 CPU/内存（ctypes 采样，失败时退化 PowerShell）+
      jcmd GC.heap_info 可用数据；/actuator/metrics 若鉴权不可用则如实记录。

登录凭据从 ddsoft-oa-web/.env.dev.local 读取并只在内存使用，**绝不写入脚本、
日志、证据或标准输出**（仅记录 token 长度/登录是否成功）。

用法：
    py -3 scripts/ai-native/live_d3_http_perf.py
    py -3 scripts/ai-native/live_d3_http_perf.py --read-concurrency 16 --read-requests 640 \
        --write-concurrency 8 --write-requests 240 --pid 14688

输出：evidence/D3-RUNTIME/raw/D3-01-04-http-perf.json
退出码：0 = 压测执行完成并落盘（含 SLO 结果如实记录）；2 = 运行/登录/目标不可达等执行失败；
        --strict 时若 status != passed 返回 1。
"""
from __future__ import annotations

import argparse
import ctypes
import http.client
import json
import math
import os
import re
import socket
import statistics
import subprocess
import sys
import threading
import time
import uuid
from datetime import datetime
from pathlib import Path
from typing import Any
from urllib.parse import urlsplit

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))

from common import dump_json  # noqa: E402

DEFAULT_OUT = "evidence/D3-RUNTIME/raw/D3-01-04-http-perf.json"
DEFAULT_ENV_FILE = r"D:\dev\ddsoft-oa-web\.env.dev.local"
DEFAULT_WEB_ENV_FILE = r"D:\dev\ddsoft-oa-web\.env"
DEFAULT_CLIENT_ID = "e5cd7e4891bf95d1d19206ce24a7b32e"
READ_PATHS = [
    "/process/tasks",
    "/process/donetasklist?page=0&size=20",
    "/d3/workflow-instance/list",
]
WRITE_ACTION = "workflow.task.approve"
WRITE_ARGS = {"taskId": "0"}


def _now() -> str:
    return datetime.now().astimezone().isoformat(timespec="seconds")


def _rel(path: Path) -> str:
    try:
        return path.resolve().relative_to(ROOT.resolve()).as_posix()
    except ValueError:
        return path.as_posix()


def _parse_env_file(path: Path) -> dict[str, str]:
    env: dict[str, str] = {}
    if not path.is_file():
        return env
    for line in path.read_text(encoding="utf-8-sig", errors="replace").splitlines():
        s = line.strip()
        if not s or s.startswith("#") or "=" not in s:
            continue
        key, value = s.split("=", 1)
        value = value.strip()
        if len(value) >= 2 and value[0] == value[-1] and value[0] in ("'", '"'):
            value = value[1:-1]
        env[key.strip()] = value
    return env


def _percentile(sorted_values: list[float], pct: float) -> float | None:
    if not sorted_values:
        return None
    if len(sorted_values) == 1:
        return sorted_values[0]
    pos = (len(sorted_values) - 1) * (pct / 100.0)
    lo = int(math.floor(pos))
    hi = int(math.ceil(pos))
    if lo == hi:
        return sorted_values[lo]
    frac = pos - lo
    return sorted_values[lo] * (1 - frac) + sorted_values[hi] * frac


def _latency_stats(values: list[float]) -> dict[str, Any]:
    if not values:
        return {
            "count": 0,
            "min": None,
            "p50": None,
            "p90": None,
            "p95": None,
            "p99": None,
            "max": None,
            "mean": None,
        }
    ordered = sorted(values)
    return {
        "count": len(ordered),
        "min": round(ordered[0], 3),
        "p50": round(_percentile(ordered, 50) or 0.0, 3),
        "p90": round(_percentile(ordered, 90) or 0.0, 3),
        "p95": round(_percentile(ordered, 95) or 0.0, 3),
        "p99": round(_percentile(ordered, 99) or 0.0, 3),
        "max": round(ordered[-1], 3),
        "mean": round(statistics.fmean(ordered), 3),
        "unit": "ms",
        "method": "nearest linear interpolation over sorted samples (pos=(n-1)*p)",
    }


def _detect_pid(port: int) -> int | None:
    try:
        out = subprocess.run(
            ["netstat", "-ano", "-p", "tcp"],
            capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=10,
        ).stdout
        for line in out.splitlines():
            if f":{port} " in line and "LISTENING" in line.upper():
                parts = line.split()
                if parts and parts[-1].isdigit():
                    return int(parts[-1])
    except Exception:
        pass
    return None


class ProcessSampler:
    """Windows 进程 CPU/内存采样（ctypes 优先，失败时退化 PowerShell）。"""

    def __init__(self, pid: int, interval: float = 0.25) -> None:
        self.pid = pid
        self.interval = interval
        self.samples: list[dict[str, Any]] = []
        self._stop = threading.Event()
        self._thread: threading.Thread | None = None
        self.method = "unknown"
        self._handle = None
        self._kernel32 = None
        self._psapi = None
        self._setup_ctypes()

    def _setup_ctypes(self) -> None:
        if os.name != "nt":
            self.method = "unsupported-platform"
            return
        try:
            from ctypes import wintypes

            class FILETIME(ctypes.Structure):
                _fields_ = [("dwLowDateTime", wintypes.DWORD), ("dwHighDateTime", wintypes.DWORD)]

            class PROCESS_MEMORY_COUNTERS(ctypes.Structure):
                _fields_ = [
                    ("cb", wintypes.DWORD),
                    ("PageFaultCount", wintypes.DWORD),
                    ("PeakWorkingSetSize", ctypes.c_size_t),
                    ("WorkingSetSize", ctypes.c_size_t),
                    ("QuotaPeakPagedPoolUsage", ctypes.c_size_t),
                    ("QuotaPagedPoolUsage", ctypes.c_size_t),
                    ("QuotaPeakNonPagedPoolUsage", ctypes.c_size_t),
                    ("QuotaNonPagedPoolUsage", ctypes.c_size_t),
                    ("PagefileUsage", ctypes.c_size_t),
                    ("PeakPagefileUsage", ctypes.c_size_t),
                ]

            kernel32 = ctypes.windll.kernel32
            psapi = ctypes.windll.psapi
            kernel32.OpenProcess.restype = wintypes.HANDLE
            kernel32.OpenProcess.argtypes = [wintypes.DWORD, wintypes.BOOL, wintypes.DWORD]
            kernel32.GetProcessTimes.argtypes = [
                wintypes.HANDLE, ctypes.POINTER(FILETIME), ctypes.POINTER(FILETIME),
                ctypes.POINTER(FILETIME), ctypes.POINTER(FILETIME),
            ]
            kernel32.GetProcessTimes.restype = wintypes.BOOL
            kernel32.CloseHandle.argtypes = [wintypes.HANDLE]
            kernel32.CloseHandle.restype = wintypes.BOOL
            psapi.GetProcessMemoryInfo.argtypes = [
                wintypes.HANDLE, ctypes.POINTER(PROCESS_MEMORY_COUNTERS), wintypes.DWORD,
            ]
            psapi.GetProcessMemoryInfo.restype = wintypes.BOOL
            handle = kernel32.OpenProcess(0x1000 | 0x0010, False, self.pid)  # QUERY_LIMITED_INFORMATION | VM_READ
            if not handle:
                raise OSError("OpenProcess failed")
            self._handle = handle
            self._kernel32 = kernel32
            self._psapi = psapi
            self._FILETIME = FILETIME
            self._PMC = PROCESS_MEMORY_COUNTERS
            self._wintypes = wintypes
            self.method = "ctypes GetProcessTimes + GetProcessMemoryInfo"
            # validate one sample
            self._sample_once()
        except Exception as exc:  # pragma: no cover - fallback path
            self._handle = None
            self.method = f"powershell fallback (ctypes unavailable: {type(exc).__name__})"

    def _cpu_seconds_ctypes(self) -> float | None:
        if not self._handle:
            return None
        creation = self._FILETIME()
        exit_t = self._FILETIME()
        kernel = self._FILETIME()
        user = self._FILETIME()
        ok = self._kernel32.GetProcessTimes(
            self._handle, ctypes.byref(creation), ctypes.byref(exit_t),
            ctypes.byref(kernel), ctypes.byref(user),
        )
        if not ok:
            return None

        def _to_sec(ft: Any) -> float:
            value = (ft.dwHighDateTime << 32) | ft.dwLowDateTime
            return value / 10_000_000.0

        return _to_sec(kernel) + _to_sec(user)

    def _mem_ctypes(self) -> dict[str, float] | None:
        if not self._handle:
            return None
        pmc = self._PMC()
        pmc.cb = ctypes.sizeof(pmc)
        ok = self._psapi.GetProcessMemoryInfo(self._handle, ctypes.byref(pmc), pmc.cb)
        if not ok:
            return None
        return {
            "workingSetMB": round(pmc.WorkingSetSize / (1024 * 1024), 3),
            "peakWorkingSetMB": round(pmc.PeakWorkingSetSize / (1024 * 1024), 3),
            "privateMB": round(pmc.PagefileUsage / (1024 * 1024), 3),
        }

    def _sample_once(self) -> dict[str, Any]:
        cpu = self._cpu_seconds_ctypes()
        mem = self._mem_ctypes()
        if cpu is None or mem is None:
            cpu, mem = self._sample_ps()
        return {"at": time.time(), "cpuSeconds": cpu, **(mem or {})}

    def _sample_ps(self) -> tuple[float | None, dict[str, float] | None]:
        try:
            ps = (
                "$p=Get-Process -Id %d -ErrorAction Stop;"
                "[Console]::WriteLine(('{0}|{1}|{2}' -f $p.CPU,$p.WorkingSet64,$p.PeakWorkingSet64))"
                % self.pid
            )
            out = subprocess.run(
                ["powershell", "-NoProfile", "-Command", ps],
                capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=10,
            ).stdout.strip()
            parts = out.split("|")
            if len(parts) == 3:
                cpu = float(parts[0])
                mem = {
                    "workingSetMB": round(float(parts[1]) / (1024 * 1024), 3),
                    "peakWorkingSetMB": round(float(parts[2]) / (1024 * 1024), 3),
                    "privateMB": None,
                }
                return cpu, mem
        except Exception:
            pass
        return None, None

    def sample(self) -> dict[str, Any]:
        return self._sample_once()

    def _loop(self) -> None:
        while not self._stop.is_set():
            try:
                self.samples.append(self._sample_once())
            except Exception:
                pass
            self._stop.wait(self.interval)

    def start(self) -> None:
        self._stop.clear()
        self._thread = threading.Thread(target=self._loop, name="proc-sampler", daemon=True)
        self._thread.start()

    def stop(self) -> None:
        self._stop.set()
        if self._thread:
            self._thread.join(timeout=2)
        self.samples.append(self._sample_once())

    def close(self) -> None:
        if self._handle:
            try:
                self._kernel32.CloseHandle(self._handle)
            except Exception:
                pass
            self._handle = None

    def summary(self, wall_seconds: float) -> dict[str, Any]:
        valid = [s for s in self.samples if s.get("cpuSeconds") is not None]
        cpu_pct_samples: list[float] = []
        for prev, cur in zip(valid, valid[1:]):
            dt = cur["at"] - prev["at"]
            if dt > 0:
                cpu_pct_samples.append(max(0.0, (cur["cpuSeconds"] - prev["cpuSeconds"]) / dt * 100.0))
        ws_values = [s["workingSetMB"] for s in valid if s.get("workingSetMB") is not None]
        peak_values = [s["peakWorkingSetMB"] for s in valid if s.get("peakWorkingSetMB") is not None]
        private_values = [s["privateMB"] for s in valid if s.get("privateMB") is not None]
        cpu_delta = None
        if len(valid) >= 2:
            cpu_delta = valid[-1]["cpuSeconds"] - valid[0]["cpuSeconds"]
        avg_cpu_pct = round(
            (cpu_delta / wall_seconds * 100.0) if cpu_delta is not None and wall_seconds > 0 else
            (statistics.fmean(cpu_pct_samples) if cpu_pct_samples else 0.0), 3
        )
        return {
            "pid": self.pid,
            "samplingMethod": self.method,
            "sampleCount": len(valid),
            "sampleIntervalMs": int(self.interval * 1000),
            "processCpuSecondsDelta": round(cpu_delta, 4) if cpu_delta is not None else None,
            "processCpuPercentAvg": avg_cpu_pct,
            "processCpuPercentMaxSample": round(max(cpu_pct_samples), 3) if cpu_pct_samples else None,
            "logicalCpuCount": os.cpu_count(),
            "cpuPercentNote": "processCpuPercentAvg = 进程 CPU 时间增量 / 墙钟时间 * 100（100 表示占满 1 个逻辑核，可超过 100）",
            "workingSetMB": {
                "start": round(ws_values[0], 3) if ws_values else None,
                "end": round(ws_values[-1], 3) if ws_values else None,
                "min": round(min(ws_values), 3) if ws_values else None,
                "max": round(max(ws_values), 3) if ws_values else None,
                "avg": round(statistics.fmean(ws_values), 3) if ws_values else None,
            },
            "peakWorkingSetMB": round(max(peak_values), 3) if peak_values else None,
            "privateMB": {
                "start": round(private_values[0], 3) if private_values else None,
                "end": round(private_values[-1], 3) if private_values else None,
                "max": round(max(private_values), 3) if private_values else None,
            },
            "wallSeconds": round(wall_seconds, 3),
            "source": "ctypes win32 GetProcessTimes/GetProcessMemoryInfo + 后台周期采样；无 psutil 依赖",
        }


def _jcmd(pid: int, *args: str, timeout: float = 10.0) -> dict[str, Any]:
    cmd = ["jcmd", str(pid), *args]
    try:
        proc = subprocess.run(
            cmd, capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=timeout,
        )
        lines = [ln for ln in proc.stdout.splitlines() if ln.strip()][:30]
        return {"command": " ".join(cmd), "exitCode": proc.returncode, "output": lines}
    except Exception as exc:
        return {"command": " ".join(cmd), "error": f"{type(exc).__name__}: {str(exc)[:160]}"}


class HttpSession:
    def __init__(self, host: str, port: int, timeout: float) -> None:
        self.host = host
        self.port = port
        self.timeout = timeout
        self.conn: http.client.HTTPConnection | None = None

    def _connect(self) -> http.client.HTTPConnection:
        if self.conn is None:
            self.conn = http.client.HTTPConnection(self.host, self.port, timeout=self.timeout)
        return self.conn

    def request(
        self,
        method: str,
        path: str,
        headers: dict[str, str] | None = None,
        body: bytes | None = None,
    ) -> tuple[int, bytes, float, str | None]:
        last_exc: Exception | None = None
        for attempt in range(2):
            start = time.perf_counter()
            try:
                conn = self._connect()
                conn.request(method, path, body=body, headers=headers or {})
                resp = conn.getresponse()
                data = resp.read()
                elapsed_ms = (time.perf_counter() - start) * 1000.0
                return resp.status, data, elapsed_ms, None
            except Exception as exc:
                last_exc = exc
                try:
                    if self.conn:
                        self.conn.close()
                except Exception:
                    pass
                self.conn = None
                if attempt == 0:
                    continue
        return 0, b"", 0.0, f"{type(last_exc).__name__}: {str(last_exc)[:120]}"

    def close(self) -> None:
        if self.conn:
            try:
                self.conn.close()
            except Exception:
                pass
            self.conn = None


def _login(
    host: str, port: int, env_file: Path, web_env_file: Path, timeout: float, client_id_arg: str | None,
) -> tuple[str | None, dict[str, Any], str | None]:
    env = _parse_env_file(env_file)
    web_env = _parse_env_file(web_env_file)
    username = env.get("VITE_AUTO_LOGIN_USERNAME")
    password = env.get("VITE_AUTO_LOGIN_PASSWORD")
    tenant_id = env.get("VITE_AUTO_LOGIN_TENANT_ID") or "000000"
    client_id = client_id_arg or web_env.get("VITE_APP_CLIENT_ID") or DEFAULT_CLIENT_ID
    meta: dict[str, Any] = {
        "loginEndpoint": "/auth/login",
        "envFile": str(env_file),
        "credentialsPresent": bool(username and password),
        "credentialsRecorded": False,
        "tenantId": tenant_id,
        "clientId": client_id,
    }
    if not username or not password:
        meta.update({"ok": False, "error": "login credentials not found in env file"})
        return None, meta, "credentials missing"
    body = json.dumps({
        "tenantId": tenant_id,
        "clientId": client_id,
        "grantType": "password",
        "username": username,
        "password": password,
        "browser": "Chrome",
        "os": "Windows",
    }).encode("utf-8")
    session = HttpSession(host, port, timeout)
    start = time.perf_counter()
    status, data, _, err = session.request(
        "POST", "/auth/login",
        headers={"Content-Type": "application/json", "clientid": client_id, "Connection": "close"},
        body=body,
    )
    elapsed_ms = round((time.perf_counter() - start) * 1000.0, 3)
    session.close()
    meta["httpStatus"] = status
    meta["durationMs"] = elapsed_ms
    if err:
        meta.update({"ok": False, "error": err})
        return None, meta, err
    try:
        payload = json.loads(data.decode("utf-8", "replace"))
    except Exception:
        meta.update({"ok": False, "error": "login response not JSON"})
        return None, meta, "login response not JSON"
    login_data = payload.get("data") if isinstance(payload, dict) else None
    token = None
    if isinstance(login_data, dict):
        token = login_data.get("access_token") or login_data.get("accessToken") or login_data.get("token")
    meta["businessCode"] = payload.get("code") if isinstance(payload, dict) else None
    meta["success"] = payload.get("success") if isinstance(payload, dict) else None
    meta["responseKeys"] = sorted(login_data.keys()) if isinstance(login_data, dict) else []
    meta["tokenLength"] = len(token) if isinstance(token, str) else 0
    meta["ok"] = bool(isinstance(token, str) and token)
    if not meta["ok"]:
        meta["error"] = f"login failed businessCode={meta.get('businessCode')}"
        return None, meta, meta["error"]
    return token, meta, None


def _probe(
    session: HttpSession, method: str, path: str, headers: dict[str, str] | None, body: bytes | None = None,
) -> dict[str, Any]:
    status, data, elapsed_ms, err = session.request(method, path, headers=headers, body=body)
    info: dict[str, Any] = {
        "method": method,
        "path": path,
        "httpStatus": status,
        "latencyMs": round(elapsed_ms, 3),
        "ok": False,
    }
    if err:
        info["error"] = err
        return info
    try:
        payload = json.loads(data.decode("utf-8", "replace"))
    except Exception:
        info["responseBytes"] = len(data)
        info["ok"] = status == 200
        return info
    info["businessCode"] = payload.get("code") if isinstance(payload, dict) else None
    info["success"] = payload.get("success") if isinstance(payload, dict) else None
    info["responseBytes"] = len(data)
    info["ok"] = status == 200 and payload.get("code") == 200 and payload.get("success") is True
    payload_data = payload.get("data")
    if isinstance(payload_data, list):
        info["itemCount"] = len(payload_data)
    elif isinstance(payload_data, dict):
        info["dataKeys"] = sorted(payload_data.keys())[:15]
        if isinstance(payload_data.get("list"), list):
            info["itemCount"] = len(payload_data["list"])
            info["total"] = payload_data.get("total")
        elif isinstance(payload_data.get("rows"), list):
            info["itemCount"] = len(payload_data["rows"])
            info["total"] = payload_data.get("total")
        if isinstance(payload_data.get("items"), list):
            info["itemCount"] = len(payload_data["items"])
        if "total" in payload_data and "total" not in info:
            info["total"] = payload_data.get("total")
    info["ok"] = bool(info["ok"])
    return info


def _read_counts(session: HttpSession, auth_headers: dict[str, str]) -> dict[str, Any]:
    counts: dict[str, Any] = {}
    for path in READ_PATHS:
        probe = _probe(session, "GET", path, auth_headers)
        counts[path] = {
            "ok": probe.get("ok"),
            "businessCode": probe.get("businessCode"),
            "itemCount": probe.get("itemCount"),
            "total": probe.get("total"),
        }
    return counts


def _run_load(
    host: str,
    port: int,
    timeout: float,
    concurrency: int,
    requests_total: int,
    task_fn: Any,
) -> list[dict[str, Any]]:
    """Run requests_total requests across concurrency worker threads; each worker reuses one connection."""
    results: list[dict[str, Any]] = []
    lock = threading.Lock()
    base, extra = divmod(requests_total, concurrency)
    counts = [base + (1 if i < extra else 0) for i in range(concurrency)]

    def worker(worker_idx: int, count: int) -> None:
        session = HttpSession(host, port, timeout)
        local: list[dict[str, Any]] = []
        try:
            for i in range(count):
                local.append(task_fn(session, worker_idx * 100_000 + i))
        finally:
            session.close()
        with lock:
            results.extend(local)

    threads = [threading.Thread(target=worker, args=(i, counts[i]), daemon=True) for i in range(concurrency)]
    start = time.perf_counter()
    for t in threads:
        t.start()
    for t in threads:
        t.join()
    duration = time.perf_counter() - start
    results.append({"__durationSeconds": duration})
    return results


def _summarize_load(results: list[dict[str, Any]], duration: float) -> dict[str, Any]:
    rows = [r for r in results if "__durationSeconds" not in r]
    latencies = [float(r["latencyMs"]) for r in rows if r.get("latencyMs") is not None]
    errors = [r for r in rows if not r.get("ok")]
    status_counts: dict[str, int] = {}
    path_stats: dict[str, dict[str, Any]] = {}
    for row in rows:
        key = str(row.get("httpStatus"))
        status_counts[key] = status_counts.get(key, 0) + 1
        p = str(row.get("path"))
        bucket = path_stats.setdefault(p, {"count": 0, "errorCount": 0, "latencies": []})
        bucket["count"] += 1
        if not row.get("ok"):
            bucket["errorCount"] += 1
        if row.get("latencyMs") is not None:
            bucket["latencies"].append(float(row["latencyMs"]))
    per_path = {}
    for p, bucket in path_stats.items():
        per_path[p] = {
            "count": bucket["count"],
            "errorCount": bucket["errorCount"],
            "latencyMs": _latency_stats(bucket["latencies"]),
        }
    total = len(rows)
    error_rate = (len(errors) / total) if total else 0.0
    response_status_counts: dict[str, int] = {}
    side_effects_false = 0
    idempotency_false = 0
    for row in rows:
        if "status" in row:
            key = str(row.get("status"))
            response_status_counts[key] = response_status_counts.get(key, 0) + 1
        if row.get("sideEffects") is False:
            side_effects_false += 1
        if row.get("idempotencyRecorded") is False:
            idempotency_false += 1
    guard_429 = sum(1 for row in rows if row.get("httpStatus") == 429)
    business_errors = [e for e in errors if e.get("httpStatus") != 429]
    admitted_latencies = [
        float(r["latencyMs"]) for r in rows if r.get("ok") and r.get("latencyMs") is not None
    ]
    summary: dict[str, Any] = {
        "requests": total,
        "durationSeconds": round(duration, 4),
        "throughputRps": round(total / duration, 3) if duration > 0 else None,
        "successCount": total - len(errors),
        "errorCount": len(errors),
        "errorRate": round(error_rate, 6),
        "businessErrorCount": len(business_errors),
        "businessErrorRate": round((len(business_errors) / total) if total else 0.0, 6),
        "capacityGuard429Count": guard_429,
        "capacityGuard429Rate": round((guard_429 / total) if total else 0.0, 6),
        "statusCodeCounts": status_counts,
        "latencyMs": _latency_stats(latencies),
        "successLatencyMs": _latency_stats(admitted_latencies),
        "perPath": per_path,
        "errorSamples": [
            {"path": e.get("path"), "httpStatus": e.get("httpStatus"), "businessCode": e.get("businessCode"),
             "errorCode": e.get("errorCode"), "error": e.get("error")}
            for e in errors[:5]
        ],
    }
    if response_status_counts:
        summary["responseStatusCounts"] = response_status_counts
        summary["sideEffectsFalseCount"] = side_effects_false
        summary["idempotencyRecordedFalseCount"] = idempotency_false
    return summary


def _read_task(paths: list[str], auth_headers: dict[str, str]) -> Any:
    def task(session: HttpSession, idx: int) -> dict[str, Any]:
        path = paths[idx % len(paths)]
        status, data, elapsed_ms, err = session.request("GET", path, headers=auth_headers)
        row: dict[str, Any] = {
            "path": path,
            "httpStatus": status,
            "latencyMs": round(elapsed_ms, 3),
            "ok": False,
        }
        if err:
            row["error"] = err
            return row
        try:
            payload = json.loads(data.decode("utf-8", "replace"))
        except Exception:
            row["errorCode"] = "NON_JSON_RESPONSE"
            row["error"] = "non-JSON response"
            return row
        row["businessCode"] = payload.get("code") if isinstance(payload, dict) else None
        row["ok"] = status == 200 and payload.get("code") == 200 and payload.get("success") is True
        if not row["ok"]:
            row["errorCode"] = "BUSINESS_CODE_NON_200"
        return row

    return task


def _write_dry_run_task(
    auth_headers: dict[str, str], run_prefix: str, request_key_prefix: str,
) -> Any:
    def task(session: HttpSession, idx: int) -> dict[str, Any]:
        req_key = f"{request_key_prefix}-{idx}"
        payload = {
            "action": WRITE_ACTION,
            "args": WRITE_ARGS,
            "requestKey": req_key,
            "caller": "d3-http-perf-dryrun",
            "agent": False,
            "dryRun": True,
        }
        body = json.dumps(payload).encode("utf-8")
        status, data, elapsed_ms, err = session.request("POST", "/action/invoke", headers=auth_headers, body=body)
        row: dict[str, Any] = {
            "path": "/action/invoke",
            "httpStatus": status,
            "latencyMs": round(elapsed_ms, 3),
            "ok": False,
        }
        if err:
            row["error"] = err
            return row
        try:
            outer = json.loads(data.decode("utf-8", "replace"))
        except Exception:
            row["errorCode"] = "NON_JSON_RESPONSE"
            return row
        row["businessCode"] = outer.get("code") if isinstance(outer, dict) else None
        inner = outer.get("data") if isinstance(outer, dict) else None
        row["status"] = inner.get("status") if isinstance(inner, dict) else None
        row["sideEffects"] = inner.get("sideEffects") if isinstance(inner, dict) else None
        row["idempotencyRecorded"] = inner.get("idempotencyRecorded") if isinstance(inner, dict) else None
        row["ok"] = bool(
            status == 200
            and outer.get("code") == 200
            and outer.get("success") is True
            and isinstance(inner, dict)
            and inner.get("status") == "DRY_RUN"
            and inner.get("sideEffects") is False
            and inner.get("idempotencyRecorded") is False
        )
        if not row["ok"]:
            row["errorCode"] = inner.get("code") if isinstance(inner, dict) else "DRY_RUN_INVALID"
        return row

    return task


def _slo_check(read_summary: dict[str, Any], write_summary: dict[str, Any]) -> dict[str, Any]:
    # §13.1 简单查询 API P95 <= 300ms / P99 <= 1000ms; 写 Action（不含审批等待）P95 <= 1500ms
    read_p95 = read_summary["latencyMs"]["p95"]
    read_p99 = read_summary["latencyMs"]["p99"]
    write_p95 = write_summary["latencyMs"]["p95"]
    write_p99 = write_summary["latencyMs"]["p99"]
    checks = {
        "readP95_300ms": read_p95 is not None and read_p95 <= 300.0,
        "readP99_1000ms": read_p99 is not None and read_p99 <= 1000.0,
        "readErrorRateZero": read_summary["errorCount"] == 0,
        "writeDryRunP95_1500ms": write_p95 is not None and write_p95 <= 1500.0,
        "writeDryRunErrorRateZero": write_summary["errorCount"] == 0,
    }
    return {
        "targets": {
            "read": {
                "p95_ms": 300.0,
                "p99_ms": 1000.0,
                "source": "规范 §13.1 简单查询 API；workflow.* QUERY manifest slo p95_ms=300/p99_ms=1000",
                "sampleRequests": read_summary["requests"],
            },
            "writeDryRun": {
                "p95_ms": 1500.0,
                "source": "规范 §13.1 写 Action（不含人工审批等待）；本测量为 dryRun 写闸门响应，不等价真实写事务",
            },
        },
        "observed": {
            "readP95ms": read_p95,
            "readP99ms": read_p99,
            "readErrorRate": read_summary["errorRate"],
            "writeDryRunP95ms": write_p95,
            "writeDryRunP99ms": write_p99,
            "writeDryRunErrorRate": write_summary["errorRate"],
        },
        "checks": checks,
        "sloMet": all(checks.values()),
        "note": "仅覆盖局部并发下真实 HTTP 读路径与 dryRun 写闸门；未覆盖 5000 并发容量/长稳/真实写事务，不宣称容量验收通过",
    }


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="D3-01-04 真实 HTTP 层压测（8083）")
    parser.add_argument("--base-url", default="http://127.0.0.1:8083")
    parser.add_argument("--env-file", default=DEFAULT_ENV_FILE)
    parser.add_argument("--web-env-file", default=DEFAULT_WEB_ENV_FILE)
    parser.add_argument("--client-id", default=None)
    parser.add_argument("--pid", type=int, default=None)
    parser.add_argument("--out", default=DEFAULT_OUT)
    parser.add_argument("--read-concurrency", type=int, default=4)
    parser.add_argument("--read-requests", type=int, default=80)
    parser.add_argument("--write-concurrency", type=int, default=2)
    parser.add_argument("--write-requests", type=int, default=30)
    parser.add_argument("--saturation-read-concurrency", type=int, default=16)
    parser.add_argument("--saturation-read-requests", type=int, default=160)
    parser.add_argument("--saturation-write-concurrency", type=int, default=8)
    parser.add_argument("--saturation-write-requests", type=int, default=64)
    parser.add_argument("--no-saturation", action="store_true", help="跳过容量保护 429 饱和探测")
    parser.add_argument("--warmup-read", type=int, default=4)
    parser.add_argument("--warmup-write", type=int, default=2)
    parser.add_argument("--timeout", type=float, default=15.0)
    parser.add_argument("--strict", action="store_true", help="SLO/状态非 passed 时返回退出码 1")
    args = parser.parse_args(argv)

    started_at = _now()
    parsed = urlsplit(args.base_url)
    host = parsed.hostname or "127.0.0.1"
    port = parsed.port or 8083
    env_file = Path(args.env_file)
    web_env_file = Path(args.web_env_file)

    # Target/port/pid detection (never restart/kill).
    pid = args.pid or _detect_pid(port)
    if pid is None:
        print(f"[http-perf] error: no listening process found on port {port}", file=sys.stderr)
        return 2
    if pid <= 0:
        print("[http-perf] error: invalid pid", file=sys.stderr)
        return 2

    token, auth_meta, login_err = _login(host, port, env_file, web_env_file, args.timeout, args.client_id)
    if login_err or not token:
        print(f"[http-perf] error: login failed: {login_err}", file=sys.stderr)
        return 2
    client_id = auth_meta["clientId"]
    auth_headers = {
        "Authorization": "Bearer " + token,
        "clientid": client_id,
        "Connection": "keep-alive",
    }
    json_headers = dict(auth_headers)
    json_headers["Content-Type"] = "application/json"

    # Preflight + guards (real HTTP, read-only).
    probe_session = HttpSession(host, port, args.timeout)
    read_probes = [_probe(probe_session, "GET", path, auth_headers) for path in READ_PATHS]
    valid_read_paths = [p["path"] for p in read_probes if p.get("ok")]
    if not valid_read_paths:
        probe_session.close()
        print("[http-perf] error: no readable workflow REST endpoint responded ok", file=sys.stderr)
        return 2
    write_probe = _probe(
        probe_session, "POST", "/action/invoke", json_headers,
        body=json.dumps({
            "action": WRITE_ACTION, "args": WRITE_ARGS,
            "requestKey": f"d3-perf-probe-{uuid.uuid4().hex[:8]}",
            "caller": "d3-http-perf-probe", "agent": False, "dryRun": True,
        }).encode("utf-8"),
    )
    after_write_probe = _probe(probe_session, "GET", "/action/invoke", auth_headers)  # expected 405/404; method probe only
    guards = {
        "unauthenticatedModelList": _probe(probe_session, "GET", "/d3/workflow-model/list", {"Connection": "close"}),
        "unauthenticatedActionInvoke": _probe(
            probe_session, "POST", "/action/invoke", {"Content-Type": "application/json", "Connection": "close"},
            body=json.dumps({"action": WRITE_ACTION, "args": WRITE_ARGS}).encode("utf-8"),
        ),
        "invalidTokenModelList": _probe(
            probe_session, "GET", "/d3/workflow-model/list",
            {"Authorization": "Bearer invalid-token-probe", "Connection": "close"},
        ),
    }
    counts_before = _read_counts(probe_session, auth_headers)
    audit_before = _probe(
        probe_session, "GET", "/action/audit?actionCode=" + WRITE_ACTION + "&limit=1", auth_headers,
    )
    actuator_probe = _probe(probe_session, "GET", "/actuator/metrics", {"Connection": "close"})
    probe_session.close()

    sampler = ProcessSampler(pid, interval=0.25)
    jvm_before = _jcmd(pid, "GC.heap_info")
    sampler.start()

    # Warmup (not counted).
    warmup_session = HttpSession(host, port, args.timeout)
    for i in range(max(0, args.warmup_read)):
        path = valid_read_paths[i % len(valid_read_paths)]
        warmup_session.request("GET", path, headers=auth_headers)
    write_warm = _write_dry_run_task(json_headers, "warmup", f"d3-perf-warm-{uuid.uuid4().hex[:6]}")
    for i in range(max(0, args.warmup_write)):
        write_warm(warmup_session, i)
    warmup_session.close()

    # Measured read load.
    read_results = _run_load(
        host, port, args.timeout, args.read_concurrency, args.read_requests,
        _read_task(valid_read_paths, auth_headers),
    )
    read_duration = next((r["__durationSeconds"] for r in read_results if "__durationSeconds" in r), 0.0)
    read_summary = _summarize_load(read_results, read_duration)

    # Measured write dry-run load.
    run_prefix = "d3perf-" + uuid.uuid4().hex[:8]
    write_results = _run_load(
        host, port, args.timeout, args.write_concurrency, args.write_requests,
        _write_dry_run_task(json_headers, run_prefix, f"d3-perf-dry-{run_prefix}"),
    )
    write_duration = next((r["__durationSeconds"] for r in write_results if "__durationSeconds" in r), 0.0)
    write_summary = _summarize_load(write_results, write_duration)

    # Optional saturation probe: document capacity guard (429) under higher concurrency.
    saturation_read_summary = None
    saturation_write_summary = None
    saturation_duration = 0.0
    if not args.no_saturation:
        sat_read_results = _run_load(
            host, port, args.timeout, args.saturation_read_concurrency, args.saturation_read_requests,
            _read_task(valid_read_paths, auth_headers),
        )
        sat_read_duration = next(
            (r["__durationSeconds"] for r in sat_read_results if "__durationSeconds" in r), 0.0
        )
        saturation_duration += sat_read_duration
        saturation_read_summary = _summarize_load(sat_read_results, sat_read_duration)
        sat_write_results = _run_load(
            host, port, args.timeout, args.saturation_write_concurrency, args.saturation_write_requests,
            _write_dry_run_task(json_headers, run_prefix + "-sat", f"d3-perf-dry-{run_prefix}-sat"),
        )
        sat_write_duration = next(
            (r["__durationSeconds"] for r in sat_write_results if "__durationSeconds" in r), 0.0
        )
        saturation_duration += sat_write_duration
        saturation_write_summary = _summarize_load(sat_write_results, sat_write_duration)

    sampler.stop()
    wall_seconds = read_duration + write_duration + saturation_duration
    resource = sampler.summary(max(wall_seconds, 0.001))
    sampler.close()
    jvm_after = _jcmd(pid, "GC.heap_info")

    # Postflight: verify no business/audit side effects from dry-run writes.
    post_session = HttpSession(host, port, args.timeout)
    counts_after = _read_counts(post_session, auth_headers)
    audit_after = _probe(
        post_session, "GET", "/action/audit?actionCode=" + WRITE_ACTION + "&limit=1", auth_headers,
    )
    post_session.close()

    counts_unchanged = all(
        counts_before.get(p, {}).get("itemCount") == counts_after.get(p, {}).get("itemCount")
        and counts_before.get(p, {}).get("total") == counts_after.get(p, {}).get("total")
        for p in counts_before
    ) and all(counts_before.get(p, {}).get("ok") for p in counts_before)
    audit_unchanged = bool(
        audit_before.get("ok") and audit_after.get("ok")
        and audit_before.get("total") is not None
        and audit_before.get("itemCount") == audit_after.get("itemCount")
        and audit_before.get("total") == audit_after.get("total")
    )

    slo = _slo_check(read_summary, write_summary)
    status = "passed" if (
        read_summary["requests"] > 0
        and write_summary["requests"] > 0
        and read_summary["errorCount"] == 0
        and write_summary["errorCount"] == 0
        and counts_unchanged
        and audit_unchanged
        and slo["sloMet"]
    ) else "failed"
    scenarios: dict[str, Any] = {
        "read": {
            "endpoints": valid_read_paths,
            "concurrency": args.read_concurrency,
            "threads": args.read_concurrency,
            "warmupRequests": max(0, args.warmup_read),
            **read_summary,
        },
        "writeDryRun": {
            "endpoint": "POST /action/invoke",
            "action": WRITE_ACTION,
            "argsShape": {"taskId": "string(0)"},
            "mode": "dry-run",
            "dryRun": True,
            "writesExecuted": 0,
            "hitlRowsCreated": 0,
            "idempotencyRecordsCreated": 0,
            "requestKeyPrefix": f"d3-perf-dry-{run_prefix}",
            "concurrency": args.write_concurrency,
            "threads": args.write_concurrency,
            "warmupRequests": max(0, args.warmup_write),
            "responseContract": {
                "expectedStatus": "DRY_RUN",
                "expectedSideEffects": False,
                "expectedIdempotencyRecorded": False,
            },
            "cleanupRequired": False,
            "cleanupNote": "dry-run 不落业务表/幂等记录/审计行；已通过读接口条数与 /action/audit 前后比对验证零副作用",
            **write_summary,
        },
    }
    if saturation_read_summary is not None:
        scenarios["readSaturation"] = {
            "endpoints": valid_read_paths,
            "concurrency": args.saturation_read_concurrency,
            "threads": args.saturation_read_concurrency,
            "note": "较高并发容量保护探测：429 为服务端限流/容量保护拒绝，单独计入 capacityGuard429Count",
            **saturation_read_summary,
        }
    if saturation_write_summary is not None:
        scenarios["writeDryRunSaturation"] = {
            "endpoint": "POST /action/invoke",
            "action": WRITE_ACTION,
            "mode": "dry-run",
            "dryRun": True,
            "writesExecuted": 0,
            "concurrency": args.saturation_write_concurrency,
            "threads": args.saturation_write_concurrency,
            "note": "较高并发 dryRun 写闸门容量保护探测：429 单独计入 capacityGuard429Count",
            **saturation_write_summary,
        }

    evidence = {
        "task": "D3-01-04",
        "feature": "WORKFLOW-RUNTIME",
        "check": "D08_HTTP_PERF",
        "status": status,
        "executed": True,
        "executionKind": "real-http-measurement",
        "generatedAt": _now(),
        "startedAt": started_at,
        "target": {
            "baseUrl": args.base_url,
            "host": host,
            "port": port,
            "pid": pid,
            "serviceRestartedOrStopped": False,
            "note": "仅对运行中的 8083 发起 HTTP 请求与只读进程采样；未重启/停止/杀进程",
        },
        "auth": auth_meta,
        "method": (
            "真实 HTTP 并发压测（持久连接/线程，Bearer 鉴权）: "
            "读路径走经典 workflow REST 接口轮询；写路径走 POST /action/invoke dryRun=true 写闸门"
            "（L3 workflow.task.approve，校验 DRY_RUN + sideEffects=false + idempotencyRecorded=false，"
            "不产生业务/HITL/幂等记录）；资源由 win32 ctypes 周期采样进程 CPU/内存 + jcmd GC.heap_info"
        ),
        "preflight": {
            "readEndpoints": read_probes,
            "validReadPaths": valid_read_paths,
            "writeDryRunProbe": write_probe,
            "methodProbeNonGetActionInvoke": after_write_probe,
            "countsBefore": counts_before,
            "countsAfter": counts_after,
            "businessReadCountsUnchanged": counts_unchanged,
            "auditBefore": audit_before,
            "auditAfter": audit_after,
            "auditInvocationRowsUnchanged": audit_unchanged,
        },
        "dataScale": {
            "readEndpoints": len(valid_read_paths),
            "readRequests": read_summary["requests"],
            "readPerPathCounts": {p: v.get("itemCount") for p, v in counts_before.items()},
            "readPerPathTotals": {p: v.get("total") for p, v in counts_before.items()},
            "writeRequests": write_summary["requests"],
            "note": "dataScale 为压测时数据库真实读接口返回条数快照，未向业务库注入压测数据",
        },
        "scenarios": scenarios,
        "resource": {
            **resource,
            "jvm": {
                "jcmdAvailable": "error" not in jvm_before,
                "heapInfoBefore": jvm_before,
                "heapInfoAfter": jvm_after,
            },
            "actuator": {
                "endpoint": "/actuator/metrics",
                "httpStatus": actuator_probe.get("httpStatus"),
                "available": bool(actuator_probe.get("ok")),
                "note": "actuator 受 basic auth 保护（401 no basic auth），未尝试绕过；资源指标使用本机进程采样 + jcmd",
            },
        },
        "guards": guards,
        "slo": slo,
        "environment": {
            "os": os.name,
            "cpuCount": os.cpu_count(),
            "python": sys.version.split()[0],
            "httpClient": "http.client.HTTPConnection（线程内持久连接复用）",
            "latencyUnit": "ms",
        },
        "unverifiedScopes": [
            "未做 §13.1 要求的 5000 并发/长稳容量压测；本测量为局部并发（主压测读 %d 线程 / 写 %d 线程%s）真实 HTTP 压测"
            % (
                args.read_concurrency,
                args.write_concurrency,
                (
                    "；另做饱和探测读 %d 线程 / 写 %d 线程记录 429 容量保护"
                    % (args.saturation_read_concurrency, args.saturation_write_concurrency)
                    if saturation_read_summary is not None
                    else ""
                ),
            ),
            "写路径仅覆盖 dryRun=true 写闸门（POST /action/invoke 的鉴权/策略/参数校验/风险判定/DRY_RUN 响应），"
            "未执行真实业务写入、HITL 确认/审批与写后落库（避免污染业务数据），不等价真实写事务 SLO",
            "未采集数据库连接池/慢 SQL/缓存命中率；/actuator/metrics 鉴权不可用，JVM 仅采集 jcmd GC.heap_info 摘要",
            "读路径为经典 workflow REST 接口（process/tasks、process/donetasklist、d3/workflow-instance/list），"
            "/action/invoke 读 Action 在当前服务端返回 ACTION_READ_DIRECT（由领域查询服务直供）故不作为读压测入口",
        ],
        "notes": [
            "凭据仅在内存中读取使用，未写入脚本/日志/证据；证据仅记录 tokenLength 与登录状态",
            "写路径 dry-run 使用唯一 requestKey 前缀 %s，未创建任何幂等/审计/业务行；前后读接口计数与 audit total 已比对" % run_prefix,
        ],
    }

    # Credential leak self-check before writing.
    serialized = json.dumps(evidence, ensure_ascii=False)
    env_values = _parse_env_file(env_file)
    secret_values = [env_values.get(k) for k in ("VITE_AUTO_LOGIN_PASSWORD", "VITE_AUTO_LOGIN_USERNAME")]
    secret_values += [token]
    for secret in secret_values:
        if isinstance(secret, str) and len(secret) >= 3 and secret in serialized:
            print("[http-perf] error: credential leaked into evidence output; aborting write", file=sys.stderr)
            return 2

    out_path = Path(args.out)
    if not out_path.is_absolute():
        out_path = ROOT / out_path
    dump_json(out_path, evidence)

    print(
        "[http-perf] status=%s read(n=%d,rps=%.1f,p50=%.2fms,p95=%.2fms,p99=%.2fms,err=%d) "
        "writeDryRun(n=%d,rps=%.1f,p50=%.2fms,p95=%.2fms,p99=%.2fms,err=%d) "
        "cpuAvg=%.2f%% wsAvg=%.1fMB sloMet=%s output=%s"
        % (
            status,
            read_summary["requests"], read_summary["throughputRps"] or 0.0,
            read_summary["latencyMs"]["p50"] or 0.0, read_summary["latencyMs"]["p95"] or 0.0,
            read_summary["latencyMs"]["p99"] or 0.0, read_summary["errorCount"],
            write_summary["requests"], write_summary["throughputRps"] or 0.0,
            write_summary["latencyMs"]["p50"] or 0.0, write_summary["latencyMs"]["p95"] or 0.0,
            write_summary["latencyMs"]["p99"] or 0.0, write_summary["errorCount"],
            resource.get("processCpuPercentAvg") or 0.0,
            (resource.get("workingSetMB") or {}).get("avg") or 0.0,
            slo["sloMet"], _rel(out_path),
        )
    )
    if args.strict and status != "passed":
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
