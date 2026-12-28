#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""刷新 D3-01-01..04 的真实 HTTP 端到端证据（evidence/<task>/e_e2e.json）。

只做真实 HTTP 探测，不覆盖 e_perf / e_eval：
  - 带鉴权调用各任务真实读路径（01/02/03 为治理查询 REST；04 为 POST /action/invoke workflow.todo.list）；
  - 用无效 token 做鉴权门禁对照（期望 401/403）。

登录凭据只从 ddsoft-oa-web/.env.dev.local 读取并在内存使用，绝不写入脚本、日志、证据或标准输出。
用法：
    py -3 scripts/ai-native/refresh_d3_e2e.py [--host 127.0.0.1] [--port 8083]
"""
from __future__ import annotations

import argparse
import json
import sys
import time
from datetime import datetime
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))

import live_d3_http_perf as H  # noqa: E402

TASKS: dict[str, dict[str, Any]] = {
    "D3-01-01": {"feature": "D3-WORKFLOW-MODEL", "method": "GET", "path": "/d3/workflow-model/list"},
    "D3-01-02": {"feature": "D3-WORKFLOW-INSTANCE", "method": "GET", "path": "/d3/workflow-instance/list"},
    "D3-01-03": {"feature": "D3-WF-AI-ORCH", "method": "GET", "path": "/d3/wf-ai-orch/list"},
    "D3-01-04": {
        "feature": "WORKFLOW-RUNTIME", "method": "POST", "path": "/action/invoke",
        "body": {"action": "workflow.todo.list", "args": {"limit": 10},
                 "requestKey": "d3-e2e-refresh", "caller": "d3-e2e-refresh", "agent": False},
    },
}


def _now() -> str:
    return datetime.now().astimezone().isoformat(timespec="seconds")


def _call(session: Any, method: str, path: str, headers: dict[str, str],
          body: dict[str, Any] | None) -> dict[str, Any]:
    data = json.dumps(body).encode("utf-8") if body is not None else None
    status, raw, elapsed_ms, err = session.request(method, path, headers=headers, body=data)
    parsed: Any = None
    try:
        parsed = json.loads(raw.decode("utf-8", "replace")) if raw else None
    except Exception:  # noqa: BLE001
        parsed = None
    return {
        "http": status,
        "ms": round(elapsed_ms, 3),
        "bytes": len(raw or b""),
        "json": parsed,
        "error": err,
    }


def _probe(task: str, cfg: dict[str, Any], token: str, client_id: str,
           session: Any, bad_session: Any) -> dict[str, Any]:
    auth_headers = {
        "Authorization": "Bearer " + token,
        "clientid": client_id,
        "Connection": "close",
        "Content-Type": "application/json",
    }
    bad_headers = {
        "Authorization": "Bearer invalid-token-for-gate-check",
        "clientid": client_id,
        "Connection": "close",
        "Content-Type": "application/json",
    }
    method, path = cfg["method"], cfg["path"]
    body = cfg.get("body")
    authed = _call(session, method, path, auth_headers, body)
    unauth = _call(bad_session, method, path, bad_headers, body)
    aj = authed["json"] if isinstance(authed["json"], dict) else {}
    inner = aj.get("data") if isinstance(aj.get("data"), dict) else None
    checks: dict[str, bool] = {
        "authenticated_200": authed["http"] == 200 and aj.get("code") == 200 and aj.get("success") is True,
        "json_envelope": isinstance(authed["json"], dict) and "code" in aj,
        "auth_gate_rejects_invalid_token": unauth["http"] in (401, 403),
    }
    if task == "D3-01-04":
        checks["action_status_success"] = isinstance(inner, dict) and inner.get("status") == "SUCCESS"
    passed = all(checks.values()) and not authed.get("error")
    out: dict[str, Any] = {
        "task": task,
        "feature": cfg["feature"],
        "check": "E-E2E",
        "status": "passed" if passed else "failed",
        "endpoint": path,
        "method": method,
        "timestamp": _now(),
        "authenticated": {
            "http": authed["http"],
            "code": aj.get("code"),
            "success": aj.get("success"),
            "latency_ms": authed["ms"],
            "response_bytes": authed["bytes"],
        },
        "unauthenticated": {
            "http": unauth["http"],
            "code": (unauth["json"] or {}).get("code") if isinstance(unauth["json"], dict) else None,
        },
        "assertions": checks,
        "request": {
            "path": path,
            "method": method,
            "action": (body or {}).get("action"),
            "args": (body or {}).get("args"),
        },
        "measurement": "真实 HTTP 调用 8083 Spring Boot 服务（Bearer 鉴权）+ 无效 token 鉴权拒绝对照；凭据仅在内存中使用、不落盘",
    }
    if task == "D3-01-04":
        out["actionResult"] = {
            "status": inner.get("status") if inner else None,
            "code": inner.get("code") if inner else None,
            "auditId": inner.get("auditId") if inner else None,
            "traceId": inner.get("traceId") if inner else None,
        }
    return out


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description="刷新 D3-01-01..04 真实 e_e2e 证据")
    ap.add_argument("--host", default="127.0.0.1")
    ap.add_argument("--port", type=int, default=8083)
    ap.add_argument("--env-file", default=str(H.DEFAULT_ENV_FILE))
    ap.add_argument("--web-env-file", default=str(H.DEFAULT_WEB_ENV_FILE))
    ap.add_argument("--timeout", type=float, default=10.0)
    ap.add_argument("--client-id", default=None)
    args = ap.parse_args(argv)

    token, auth_meta, err = H._login(
        args.host, args.port, Path(args.env_file), Path(args.web_env_file),
        args.timeout, args.client_id,
    )
    if err or not token:
        print(f"[e2e-refresh] login failed: {err}", file=sys.stderr)
        return 2
    client_id = auth_meta["clientId"]
    session = H.HttpSession(args.host, args.port, args.timeout)
    bad_session = H.HttpSession(args.host, args.port, args.timeout)
    results = []
    exit_code = 0
    try:
        for task, cfg in TASKS.items():
            res = _probe(task, cfg, token, client_id, session, bad_session)
            out_path = ROOT / "evidence" / task / "e_e2e.json"
            out_path.parent.mkdir(parents=True, exist_ok=True)
            out_path.write_text(json.dumps(res, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
            results.append({"task": task, "status": res["status"], "path": res["endpoint"],
                            "http": res["authenticated"]["http"], "unauth": res["unauthenticated"]["http"],
                            "latencyMs": res["authenticated"]["latency_ms"]})
            print(f"[e2e-refresh] {task} {res['endpoint']} http={res['authenticated']['http']} "
                  f"unauth={res['unauthenticated']['http']} -> {res['status']}", flush=True)
            if res["status"] != "passed":
                exit_code = 1
            time.sleep(0.2)
    finally:
        session.close()
        bad_session.close()
    print("[e2e-refresh] summary", json.dumps({
        "host": args.host, "port": args.port,
        "credentialsRecorded": False, "tokenLength": auth_meta.get("tokenLength"),
        "results": results,
    }, ensure_ascii=False))
    return exit_code


if __name__ == "__main__":
    raise SystemExit(main())
