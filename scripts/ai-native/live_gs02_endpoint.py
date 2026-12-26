#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""为 GS-02 真实模型评测登记一个专用模型端点（走真实门禁，不修改旧端点，不落密钥）。

背景：共享端点 dashscope-kernel-20261225085310 本地配额 200,000 tokens 已被多任务耗尽
（sys_model_usage 用量 200,562），/model-gateway/invoke 会 QUOTA_EXCEEDED 并本地降级。
MODEL 评测门禁已对 deepseek-v4.1-flash-1214 放行（runId=9），因此登记同模型、低优先级、
独立配额的端点供本次真实评测使用；凭据仅用 env://WORKAI_AI_API_KEY 引用。
"""
from __future__ import annotations

import datetime
import json
import os
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BASE = "http://127.0.0.1:8083"
OUT = ROOT / "evidence" / "GS-02" / "live_model_endpoint.json"
LOGIN = json.dumps({
    "clientId": "428a8310cd442757ae699df5d894f051", "grantType": "password",
    "tenantId": "000000", "username": "admin", "password": "admin123",
}).encode("utf-8")


def main() -> int:
    base_url = (os.environ.get("WORKAI_AI_BASE_URL") or "").strip()
    model = (os.environ.get("WORKAI_AI_MODEL") or "deepseek-v4.1-flash-1214").strip()
    if not base_url:
        print("[gs02-endpoint] WORKAI_AI_BASE_URL 未设置：请先 . 'C:\\Users\\45113\\oa-dev-env.ps1'")
        return 2
    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=30) as r:
        tok = json.loads(r.read().decode("utf-8"))["data"]["access_token"]
    code = "gs02-live-model-%s" % time.strftime("%Y%m%d%H%M%S")
    body = {
        "code": code, "provider": "aliyun-dashscope", "model": model,
        "apiKeyRef": "env://WORKAI_AI_API_KEY", "baseUrl": base_url,
        "capabilities": ["chat"], "dataRegion": "CN",
        "quotaTokens": 300000, "costPer1k": 0.01, "priority": 50,
    }
    rq = urllib.request.Request(BASE + "/model-gateway/endpoints",
                                data=json.dumps(body, ensure_ascii=False).encode("utf-8"),
                                headers={"Content-Type": "application/json", "Authorization": "Bearer " + tok},
                                method="POST")
    try:
        with urllib.request.urlopen(rq, timeout=60) as r:
            j = json.loads(r.read().decode("utf-8", "replace"))
    except urllib.error.HTTPError as e:
        print("[gs02-endpoint] HTTP %s %s" % (e.code, e.read().decode("utf-8", "replace")[:400]))
        return 1
    d = j.get("data") or {}
    base_host = base_url.split("://", 1)[-1].split("/", 1)[0]
    out = {
        "task": "GS-02", "check": "E-EVAL-live model endpoint registration",
        "generatedAt": datetime.datetime.now().astimezone().isoformat(timespec="seconds"),
        "endpointCode": code, "provider": d.get("provider"), "model": d.get("model"),
        "status": d.get("status"), "routable": d.get("routable"),
        "evalGate": d.get("evalGate"), "quotaTokens": d.get("quotaTokens"),
        "priority": d.get("priority"), "apiKeyRef": d.get("apiKeyRef"),
        "baseUrlHost": base_host,
        "reason": "共享端点 dashscope-kernel-20261225085310 本地配额 200000 tokens 已耗尽，登记专用端点做真实模型评测",
        "response": {"http": 200, "code": j.get("code"), "msg": j.get("msg")},
    }
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(out, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("[gs02-endpoint] code=%s status=%s routable=%s gate=%s" % (
        code, d.get("status"), d.get("routable"), (d.get("evalGate") or {}).get("allowed")))
    return 0 if d.get("status") == "ACTIVE" and d.get("routable") is True else 1


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    raise SystemExit(main())
