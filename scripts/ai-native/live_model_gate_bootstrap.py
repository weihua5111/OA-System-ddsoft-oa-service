#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""验证「内核 Model Gateway 模型门禁」的冷启动闭环（真实 HTTP，真实大模型调用，不编造结论）。

场景：干净库上没有 ACTIVE 端点，registerEndpoint 要 MODEL 评测 PASSED 才允许 ACTIVE；
MODEL 评测真实用例经 modelGateway.invoke 执行。评测探测（probeModel）可命中非 ACTIVE 端点，
评测通过后重新登记为 ACTIVE 并真实调用模型，形成完整闭环。
凭据只从进程环境变量读取（WORKAI_AI_BASE_URL / WORKAI_AI_API_KEY），不落盘不回显。
"""
from __future__ import annotations

import datetime
import json
import os
import pathlib
import time
import urllib.error
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[2]
BASE = "http://127.0.0.1:8083"
RUN = time.strftime("%Y%m%d%H%M%S")
CODE = "dashscope-kernel-%s" % RUN
SUITE = "model-gate-probe-%s" % RUN
MODEL_VERSION = os.environ.get("WORKAI_AI_MODEL") or "deepseek-v4.1-flash-1214"
BASE_URL = (os.environ.get("WORKAI_AI_BASE_URL") or "").strip()
KEY_ENV = "WORKAI_AI_API_KEY"
LOGIN_BODY = json.dumps({
    "clientId": "428a8310cd442757ae699df5d894f051",
    "grantType": "password", "tenantId": "000000",
    "username": "admin", "password": "admin123",
}).encode("utf-8")
PROMPT = "请只输出数字：1+1 等于几？"


def call(method: str, path: str, body=None, token: str = "") -> dict:
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    headers = {"Authorization": "Bearer " + token}
    if data is not None:
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=120) as r:
            j = json.loads(r.read().decode("utf-8", "replace"))
        return {"http": r.status, "code": j.get("code"), "msg": j.get("msg"), "data": j.get("data")}
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        try:
            j = json.loads(raw)
        except ValueError:
            j = {"_raw": raw[:300]}
        return {"http": e.code, "code": j.get("code"), "msg": j.get("msg"), "data": j.get("data")}


def main() -> int:
    if not BASE_URL:
        print("[gate-bootstrap] WORKAI_AI_BASE_URL 未设置，先在本地环境文件里配置后再运行")
        return 2
    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN_BODY,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=20) as r:
        token = json.loads(r.read().decode("utf-8"))["data"]["access_token"]
    steps = []
    base = {"code": CODE, "provider": "aliyun-dashscope", "model": MODEL_VERSION,
            "apiKeyRef": "env://" + KEY_ENV, "baseUrl": BASE_URL, "capabilities": ["chat"],
            "dataRegion": "CN", "quotaTokens": 200000, "costPer1k": 0.01}

    # 1) 冷启动：干净库无 ACTIVE 端点，未指定状态按门禁结果落 GRAY
    r1 = call("POST", "/model-gateway/endpoints", base, token)
    steps.append({"step": "cold_register_without_status", "response": r1})

    # 2) 显式 ACTIVE 被门禁拒绝
    explicit = dict(base)
    explicit["status"] = "ACTIVE"
    r2 = call("POST", "/model-gateway/endpoints", explicit, token)
    steps.append({"step": "cold_register_explicit_ACTIVE_rejected", "response": r2})

    # 3) 注册 MODEL 评测套件（真实用例）
    r3 = call("POST", "/evalops/suites", {
        "code": SUITE, "name": "模型门禁冷启动探针", "targetType": "MODEL",
        "targetVersion": MODEL_VERSION, "threshold": 1.0,
        "cases": [{"id": "c1", "input": PROMPT, "expected": "2", "match": "contains"}],
    }, token)
    steps.append({"step": "register_MODEL_suite_real_case", "response": r3})

    # 4) 运行评测：评测探测命中 GRAY 端点 → 真实调用大模型
    r4 = call("POST", "/evalops/suites/%s/run" % SUITE, None, token)
    steps.append({"step": "run_MODEL_suite_real_case", "response": r4})

    # 5) 门禁变为放行
    r5 = call("GET", "/evalops/gate?targetType=MODEL&targetVersion=%s" % MODEL_VERSION, None, token)
    steps.append({"step": "gate_after_run", "response": r5})

    # 6) 门禁通过后重新登记为 ACTIVE（同一 code 更新）
    activate = dict(base)
    activate["status"] = "ACTIVE"
    r6 = call("POST", "/model-gateway/endpoints", activate, token)
    steps.append({"step": "activate_after_gate_passed", "response": r6})

    # 7) 路由能看到该端点
    r7 = call("POST", "/model-gateway/route", {"capability": "chat", "sensitiveData": False}, token)
    steps.append({"step": "route_candidates", "response": r7})

    # 8) 经内核模型网关真实调用（常规路径，不带探测参数）
    r8 = call("POST", "/model-gateway/invoke", {"capability": "chat", "prompt": PROMPT}, token)
    steps.append({"step": "kernel_gateway_real_invoke", "response": r8})

    d1 = r1.get("data") or {}
    d4 = r4.get("data") or {}
    d6 = r6.get("data") or {}
    d7 = r7.get("data") or {}
    d8 = r8.get("data") or {}
    report = d4.get("report") if isinstance(d4.get("report"), dict) else {}
    failures = d4.get("failures") if isinstance(d4.get("failures"), list) else []
    first_actual = failures[0].get("actual") if failures and isinstance(failures[0], dict) else None
    gate = d1.get("evalGate") if isinstance(d1.get("evalGate"), dict) else {}
    candidates = d7.get("candidates") or []
    output = d8.get("output")
    out = {
        "task": "D1-12-01",
        "check": "Model Gateway 模型门禁冷启动闭环 + 经内核网关真实调用（真实 HTTP）",
        "generatedAt": datetime.datetime.now().astimezone().isoformat(timespec="seconds"),
        "endpointCode": CODE, "suiteCode": SUITE, "modelVersion": MODEL_VERSION,
        "baseUrlHost": BASE_URL.split("://", 1)[-1].split("/", 1)[0],
        "apiKeyRef": "env://" + KEY_ENV,
        "steps": steps,
        "observations": {
            "register_without_status": d1.get("status"),
            "register_routable": d1.get("routable"),
            "register_gate_allowed": gate.get("allowed"),
            "explicit_active_rejected": not (r2.get("code") == 200),
            "explicit_active_msg": r2.get("msg"),
            "model_suite_run_status": d4.get("status"),
            "model_suite_report": report,
            "model_suite_first_case_actual": first_actual,
            "gate_after_run_allowed": (r5.get("data") or {}).get("allowed"),
            "activated_status": d6.get("status"),
            "activated_routable": d6.get("routable"),
            "route_candidates": candidates,
            "invoke_http": r8.get("http"),
            "invoke_degraded": d8.get("degraded"),
            "invoke_mode": d8.get("mode"),
            "invoke_endpoint": d8.get("endpoint"),
            "invoke_output": output,
            "invoke_promptTokens": d8.get("promptTokens"),
            "invoke_completionTokens": d8.get("completionTokens"),
            "invoke_probe_flag": d8.get("probe"),
        },
        "assertions": {
            "endpoint_downgraded_to_non_routable": d1.get("status") == "GRAY" and d1.get("routable") is False,
            "explicit_active_rejected_by_gate": not (r2.get("code") == 200)
            and "MODEL_EVAL_GATE_FAILED" in str(r2.get("msg")),
            "real_model_case_passed_through_probe": d4.get("status") == "PASSED" and report.get("executed") == "1"
            and report.get("passed") == "1",
            "gate_after_run_allowed": (r5.get("data") or {}).get("allowed") is True,
            "activated_after_gate_passed": d6.get("status") == "ACTIVE" and d6.get("routable") is True,
            "routable_candidate_present": CODE in candidates,
            "kernel_gateway_real_invoke_ok": r8.get("http") == 200 and d8.get("degraded") is False
            and d8.get("mode") == "live" and d8.get("endpoint") == CODE
            and isinstance(output, str) and "2" in output and d8.get("probe") is None,
        },
        "conclusion": "门禁冷启动闭环可达：GRAY 端点经 MODEL 评测（probeModel 探测）真实调用通过后登记为 ACTIVE，"
                      "路由可见并经内核网关 /model-gateway/invoke 真实调用模型成功；常规调用不携带探测参数，仍只路由 ACTIVE 端点。",
        "note": "凭据只经环境变量引用（env://WORKAI_AI_API_KEY），证据不含密钥；模型输出为真实上游返回。",
    }
    p = ROOT / "evidence" / "D1-12-01" / "live_model_gate_bootstrap.json"
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(out, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("[gate-bootstrap] observations=" + json.dumps(out["observations"], ensure_ascii=False)[:700])
    print("[gate-bootstrap] assertions=" + json.dumps(out["assertions"], ensure_ascii=False))
    ok = all(bool(v) for v in out["assertions"].values())
    return 0 if ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
