#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-12-01 / D1-14-01 模型端点上线评测门禁的真实运行证据（对 8083 在线服务发真实 HTTP + psql 回读）。

原则：
  - 只记录真实请求与真实响应，不编造任何数值；
  - 未覆盖的验收维度如实写入 notCovered，不得把未执行标为 passed；
  - 只向 evidence/<卡>/ 追加 live_*.json 与 summary.json 的 liveEvidence 字段，
    不删除、不改写历史段落与既有 overclaim 记录。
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
EVIDENCE = ROOT / "evidence"
BASE = "http://127.0.0.1:8083"
PSQL = os.environ.get("PSQL_BIN", r"D:\Program Files\PostgreSQL\18\bin\psql.exe")
YML = ROOT / "flowengine-server/src/main/resources/application-dev.yml"
LOGIN_BODY = json.dumps({
    "clientId": "428a8310cd442757ae699df5d894f051",
    "grantType": "password", "tenantId": "000000",
    "username": "admin", "password": "admin123",
}).encode("utf-8")

TOKEN = None
_CFG = None


def now() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def login() -> str:
    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN_BODY,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=30) as r:
        j = json.loads(r.read().decode("utf-8"))
    tok = (j.get("data") or {}).get("access_token") or (j.get("data") or {}).get("token")
    if not tok:
        raise SystemExit("login failed: %s" % json.dumps(j, ensure_ascii=False)[:300])
    return tok


def call(method: str, path: str, body=None) -> dict:
    url = BASE + path
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    headers = {"Authorization": "Bearer " + TOKEN}
    if data is not None:
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    t0 = time.perf_counter()
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            j = json.loads(r.read().decode("utf-8", "replace"))
        return {"http": r.status, "code": j.get("code"), "msg": j.get("msg"),
                "data": j.get("data"), "ms": round((time.perf_counter() - t0) * 1000, 2)}
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        try:
            j = json.loads(raw)
        except ValueError:
            j = {"_raw": raw[:300]}
        return {"http": e.code, "code": j.get("code"), "msg": j.get("msg"),
                "data": j.get("data"), "ms": round((time.perf_counter() - t0) * 1000, 2)}
    except Exception as e:  # noqa: BLE001
        return {"http": 0, "code": None, "msg": "%s: %s" % (type(e).__name__, e),
                "data": None, "ms": round((time.perf_counter() - t0) * 1000, 2)}


def ok(r: dict) -> bool:
    return r.get("http") == 200 and r.get("code") == 200


def psql(sql: str) -> list[list[str]]:
    global _CFG
    if _CFG is None:
        text = YML.read_text(encoding="utf-8")
        _CFG = {}
        m = re.search(r'jdbc:postgresql://([^:/]+):(\d+)/([^?}"\s]+)', text)
        if m:
            _CFG["host"], _CFG["port"], _CFG["db"] = m.group(1), m.group(2), m.group(3)
        m = re.search(r'SPRING_DATASOURCE_USERNAME:([^}]*)\}', text)
        if m:
            _CFG["user"] = m.group(1).strip()
        m = re.search(r'SPRING_DATASOURCE_PASSWORD:([^}]*)\}', text)
        if m:
            _CFG["password"] = m.group(1).strip()
    env = dict(os.environ)
    env["PGPASSWORD"] = _CFG.get("password", "")
    env["PGCLIENTENCODING"] = "UTF8"
    p = subprocess.run([PSQL, "-h", _CFG["host"], "-p", _CFG["port"], "-U", _CFG["user"],
                        "-d", _CFG["db"], "-t", "-A", "-F", "|", "-c", sql],
                       capture_output=True, text=True, encoding="utf-8", errors="replace",
                       env=env, timeout=120)
    if p.returncode != 0:
        return [["_psql_error", p.stderr.strip()[:300]]]
    return [line.split("|") for line in p.stdout.splitlines() if line.strip()]


def dump(task: str, name: str, obj) -> None:
    p = EVIDENCE / task / name
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def append_summary(task: str, live: dict) -> None:
    """只增补 liveEvidence 字段；不改 evidenceGrade / overclaim / regrade 等历史字段。"""
    sp = EVIDENCE / task / "summary.json"
    if not sp.exists():
        return
    s = json.loads(sp.read_text(encoding="utf-8"))
    s["liveEvidence"] = live
    sp.write_text(json.dumps(s, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def slim(r: dict) -> dict:
    return {"http": r.get("http"), "code": r.get("code"), "msg": r.get("msg"),
            "data": r.get("data"), "ms": r.get("ms")}


def d1_12_01_gate() -> dict:
    steps = []
    code = "live-gate-endpoint-%d" % int(time.time())
    base_body = {
        "code": code, "provider": "live-provider", "model": "live-model-v1",
        "apiKeyRef": "secret://live-gate", "capabilities": ["chat"],
        "dataRegion": "CN", "quotaTokens": 1000, "costPer1k": 0.01,
    }

    # 1) 显式要求 ACTIVE：门禁未过必须拒绝，且不得落库
    explicit = dict(base_body)
    explicit["status"] = "ACTIVE"
    denied = call("POST", "/model-gateway/endpoints", explicit)
    steps.append({"step": "register_explicit_active_should_be_denied", "request": explicit,
                  "response": slim(denied)})
    rows_after_denied = psql("select count(*) from sys_model_endpoint where tenant_id='000000' and code='%s';" % code)
    steps.append({"step": "db_readback_after_denied", "rows": rows_after_denied})

    # 2) 未指定状态：门禁未过必须落 GRAY（不可路由），并如实回传门禁明细
    implicit = call("POST", "/model-gateway/endpoints", base_body)
    steps.append({"step": "register_without_status_should_downgrade_to_gray",
                  "request": base_body, "response": slim(implicit)})
    rows = psql("select code, status, data_region from sys_model_endpoint "
                "where tenant_id='000000' and code='%s';" % code)
    steps.append({"step": "db_readback", "rows": rows})

    # 3) 路由不得选中未评测端点
    route = call("POST", "/model-gateway/route", {"capability": "chat", "sensitiveData": False})
    steps.append({"step": "route_should_not_pick_unevaluated_endpoint", "response": slim(route)})
    candidates = (route.get("data") or {}).get("candidates") or []

    listed = call("GET", "/model-gateway/endpoints")
    steps.append({"step": "endpoints_list", "response": slim(listed)})

    data = implicit.get("data") if isinstance(implicit.get("data"), dict) else {}
    gate = data.get("evalGate") if isinstance(data.get("evalGate"), dict) else {}
    db_status = rows[0][1] if rows and len(rows[0]) > 1 else None

    return {
        "task": "D1-12-01", "check": "E-E2E 模型端点上线评测门禁（fail-closed）真实链路",
        "generatedAt": now(), "base": BASE, "endpointCode": code, "steps": steps,
        "assertions": {
            "explicit_active_denied_by_eval_gate": (not ok(denied))
            and "MODEL_EVAL_GATE_FAILED" in str(denied.get("msg")),
            "denied_request_persisted_nothing": rows_after_denied
            and rows_after_denied[0][0] == "0",
            "implicit_register_downgraded_to_gray": ok(implicit) and data.get("status") == "GRAY",
            "response_reports_gate_and_routable": gate.get("allowed") is False
            and data.get("routable") is False and data.get("statusDowngraded") is True,
            "db_row_status_gray": db_status == "GRAY",
            "route_excludes_unevaluated_endpoint": code not in candidates,
        },
        "notCovered": [
            "门禁通过路径（落 ACTIVE）：需真实 MODEL 评测 run（PASSED + gatePassed），本机 5 个 WORKAI_AI_* 凭据全空，无法产生",
            "E-PERF 路由/调用性能：本轮未测",
            "多协议/重试/限流：非本卡本次取证范围",
        ],
    }


def main() -> int:
    global TOKEN
    TOKEN = login()
    runners = {"D1-12-01": d1_12_01_gate}
    which = sys.argv[1:] or list(runners)
    exit_code = 0
    for t in which:
        res = runners[t]()
        dump(t, "live_gate.json", res)
        append_summary(t, {
            "generatedAt": res["generatedAt"],
            "artifact": "live_gate.json",
            "script": "scripts/ai-native/live_model_gate.py",
            "assertions": res["assertions"],
            "notCovered": res["notCovered"],
            "note": "真实 HTTP + psql 回读产物；未覆盖维度如实列出，未据此上调 evidenceGrade",
        })
        passed = all(res["assertions"].values())
        print("[live] %s assertions=%s -> %s" % (
            t, json.dumps(res["assertions"], ensure_ascii=False), "PASS" if passed else "CHECK"),
            flush=True)
        if not passed:
            exit_code = 2
    return exit_code


if __name__ == "__main__":
    raise SystemExit(main())
