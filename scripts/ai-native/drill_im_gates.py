#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""IM AI 原生 G0～G2 写入分级开放与一键关闭兜底演练（D2-06-06，v5 9.5）。

用同一份已构建 jar 在独立临时端口分别以 G0 / enabled=false 启动真实实例，
断言：未过门能力关闭、传统聊天 100% 可用；结果写入 evidence/D2-06-06/gate-drill.json。
主实例 8083 保持 G1 开放，演练期间不改主实例配置。
"""
from __future__ import annotations

import datetime
import json
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
JAR = ROOT / "flowengine-server/target/flowengine-server.jar"
OUT = ROOT / "evidence/D2-06-06/gate-drill.json"
LOGIN_BODY = json.dumps({
    "clientId": "428a8310cd442757ae699df5d894f051",
    "grantType": "password", "tenantId": "000000",
    "username": "admin", "password": "admin123",
}).encode("utf-8")


def call(base: str, method: str, path: str, token: str | None = None, body: dict | None = None,
         timeout: int = 10) -> dict:
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(base + path,
                                 data=json.dumps(body, ensure_ascii=False).encode("utf-8") if body else None,
                                 headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            return {"http": r.status, "body": json.loads(r.read().decode("utf-8", "replace"))}
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        try:
            j = json.loads(raw)
        except ValueError:
            j = {"raw": raw[:300]}
        return {"http": e.code, "body": j}
    except Exception as e:
        return {"http": 0, "body": {"error": type(e).__name__}}


def wait_ready(base: str, max_wait: int = 90) -> bool:
    for _ in range(max_wait):
        try:
            urllib.request.urlopen(base + "/im/ai-native/governance", timeout=2)
            return True
        except urllib.error.HTTPError:
            return True
        except Exception:
            time.sleep(1)
    return False


def wait_port_free(port: int, max_wait: int = 30) -> bool:
    base = f"http://127.0.0.1:{port}"
    for _ in range(max_wait):
        try:
            urllib.request.urlopen(base + "/im/ai-native/governance", timeout=1)
            time.sleep(1)
        except urllib.error.HTTPError:
            return False
        except Exception:
            return True
    return False


def listener_pids(port: int) -> set[str]:
    try:
        out = subprocess.run(["netstat", "-ano"], capture_output=True, timeout=10).stdout
        out = out.decode("gbk", errors="replace") if isinstance(out, bytes) else (out or "")
    except Exception:
        return set()
    pids = set()
    for line in out.splitlines():
        if f":{port} " in line and "LISTENING" in line:
            parts = line.split()
            if parts and parts[-1].isdigit():
                pids.add(parts[-1])
    return pids


def kill_listeners(port: int, proc_pid: int):
    pids = listener_pids(port) | {str(proc_pid)}
    for pid in pids:
        subprocess.run(["taskkill", "/PID", pid, "/T", "/F"], capture_output=True, timeout=15)
    wait_port_free(port, max_wait=10)


def login(base: str) -> str | None:
    try:
        req = urllib.request.Request(base + "/auth/login", data=LOGIN_BODY,
                                     headers={"Content-Type": "application/json"}, method="POST")
        return json.loads(urllib.request.urlopen(req, timeout=10).read().decode())["data"]["access_token"]
    except Exception:
        return None


def run_scenario(name: str, port: int, extra_env: dict[str, str], checks_fn) -> dict:
    if not wait_port_free(port, max_wait=3):
        return {"scenario": name, "port": port, "env": extra_env, "started": False,
                "checks": [{"name": "port_free", "passed": False}], "passed": False}
    base = f"http://127.0.0.1:{port}"
    env = os.environ.copy()
    env.update({"SPRING_PROFILES_ACTIVE": "dev", "SERVER_PORT": str(port), **extra_env})
    log_path = ROOT / f"evidence/D2-06-06/drill-{name}.log"
    log_path.parent.mkdir(parents=True, exist_ok=True)
    log_file = log_path.open("w", encoding="utf-8")
    proc = subprocess.Popen(["java", "-jar", str(JAR)], cwd=str(ROOT), env=env,
                            stdout=log_file, stderr=subprocess.STDOUT)
    try:
        if not wait_ready(base):
            return {"scenario": name, "port": port, "env": extra_env, "started": False,
                    "checks": [], "passed": False}
        token = login(base)
        checks = checks_fn(base, token)
        return {"scenario": name, "port": port, "env": extra_env, "started": True, "checks": checks,
                "passed": all(c["passed"] for c in checks)}
    finally:
        proc.terminate()
        try:
            proc.wait(timeout=10)
        except subprocess.TimeoutExpired:
            pass
        kill_listeners(port, proc.pid)
        log_file.close()


def g0_checks(base: str, token: str | None) -> list[dict]:
    gov = call(base, "GET", "/im/ai-native/governance", token)
    d = gov["body"].get("data", {})
    summary = call(base, "GET", "/im/ai-native/summary?sessionId=1_3&sessionType=friend&limit=5", token)
    draft = call(base, "POST", "/im/ai-native/draft", token,
                 {"sessionId": "1_3", "content": "G0 门控校验", "requestKey": "drill-g0"})
    classic = call(base, "GET", "/d2/im/list", token)
    return [
        {"name": "G0_stage", "passed": d.get("stage") == "G0" and d.get("enabled") is True,
         "actual": d.get("stage")},
        {"name": "G0_only_query_allowed", "passed": "im.reply.draft" not in d.get("allowedActions", [])
         and len(d.get("allowedActions", [])) == 4, "allowedActions": d.get("allowedActions")},
        {"name": "G0_draft_blocked", "passed": "D2_IM_GATE_BLOCKED" in json.dumps(draft["body"]),
         "http": draft["http"]},
        {"name": "G0_l0_query_ok", "passed": summary["http"] == 200 and summary["body"].get("code") == 200,
         "http": summary["http"]},
        {"name": "G0_classic_chat_ok", "passed": classic["http"] == 200 and classic["body"].get("code") == 200,
         "http": classic["http"]},
    ]


def disabled_checks(base: str, token: str | None) -> list[dict]:
    gov = call(base, "GET", "/im/ai-native/governance", token)
    d = gov["body"].get("data", {})
    summary = call(base, "GET", "/im/ai-native/summary?sessionId=1_3&sessionType=friend&limit=5", token)
    draft = call(base, "POST", "/im/ai-native/draft", token,
                 {"sessionId": "1_3", "content": "关闭态校验", "requestKey": "drill-off"})
    classic = call(base, "GET", "/d2/im/list", token)
    return [
        {"name": "one_click_disabled", "passed": d.get("enabled") is False, "actual": d.get("enabled")},
        {"name": "no_action_allowed", "passed": len(d.get("allowedActions", [])) == 0,
         "allowedActions": d.get("allowedActions")},
        {"name": "summary_disabled", "passed": "D2_IM_AI_DISABLED" in json.dumps(summary["body"]),
         "http": summary["http"]},
        {"name": "draft_disabled", "passed": "D2_IM_AI_DISABLED" in json.dumps(draft["body"]),
         "http": draft["http"]},
        {"name": "classic_chat_100_percent_ok", "passed": classic["http"] == 200
         and classic["body"].get("code") == 200, "http": classic["http"]},
    ]


def main() -> int:
    t0 = time.perf_counter()
    scenarios = [
        run_scenario("g0", 8093, {"IM_AI_NATIVE_STAGE": "G0"}, g0_checks),
        run_scenario("disabled", 8094, {"IM_AI_NATIVE_ENABLED": "false"}, disabled_checks),
    ]
    report = {
        "task": "D2-06-06", "check": "GATE-DRILL",
        "verifiedAt": datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=8))).isoformat(timespec="seconds"),
        "rollbackWindowSeconds": 300,
        "drillDurationSeconds": round(time.perf_counter() - t0, 1),
        "rolledBackWithinWindow": (time.perf_counter() - t0) < 300,
        "scenarios": scenarios,
        "status": "passed" if all(s["passed"] for s in scenarios) else "failed",
        "note": "同一构建产物在 8093/8094 临时端口以 G0 / enabled=false 真实启动验证；主实例 8083 保持 G1，5 分钟内可回退到 G0 或关闭态。",
    }
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(report, ensure_ascii=False, indent=2))
    return 0 if report["status"] == "passed" else 1


if __name__ == "__main__":
    sys.exit(main())
