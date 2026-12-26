#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""把大模型接入配置写进系统（等价于 AI 模型管理页面 /ai/model 的表单操作），并做真实连通性测试。

配置落库位置：`fe_ai_provider`（厂商：baseUrl + 加密后的 apiKey）与 `fe_ai_model`（模型）,
由 workai 的 AiModelAdmin 接口维护；密钥经 AiSecretCipher 加密后入库，**不写任何仓库文件**。

用法（密钥只从环境变量读，不落盘、不回显）：
  $env:AI_BASE_URL='https://.../compatible-mode/v1'
  $env:AI_API_KEY='sk-...'
  $env:AI_MODEL_KEY='deepseek-...'
  py scripts/ai-native/setup_model_provider.py
"""
from __future__ import annotations

import datetime
import json
import os
import pathlib
import urllib.error
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[2]
BASE = "http://127.0.0.1:8083"
LOGIN_BODY = json.dumps({
    "clientId": "428a8310cd442757ae699df5d894f051",
    "grantType": "password", "tenantId": "000000",
    "username": "admin", "password": "admin123",
}).encode("utf-8")

PROVIDER_CODE = os.environ.get("AI_PROVIDER_CODE", "dashscope")
PROVIDER_NAME = os.environ.get("AI_PROVIDER_NAME", "阿里云百炼 Token Plan")
MODEL_KEY = os.environ.get("AI_MODEL_KEY", "")
BASE_URL = os.environ.get("AI_BASE_URL", "")
API_KEY = os.environ.get("AI_API_KEY", "")


def login() -> str:
    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN_BODY,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=20) as r:
        return json.loads(r.read().decode("utf-8"))["data"]["access_token"]


def call(method: str, path: str, body=None, token: str = "") -> dict:
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    headers = {"Authorization": "Bearer " + token}
    if data is not None:
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=90) as r:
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
    if not (BASE_URL and API_KEY and MODEL_KEY):
        raise SystemExit("缺少环境变量 AI_BASE_URL / AI_API_KEY / AI_MODEL_KEY")
    token = login()
    steps = []

    providers = call("GET", "/workai/admin/model/providers", None, token)
    existing = None
    for p in (providers.get("data") or []):
        if str(p.get("code")) == PROVIDER_CODE:
            existing = p
            break

    provider_body = {
        "code": PROVIDER_CODE, "name": PROVIDER_NAME, "baseUrl": BASE_URL,
        "type": "OPENAI", "apiKey": API_KEY, "status": "1",
        "timeoutSeconds": 120, "maxOutputTokens": 4096, "remark": "2026-12-25 接入大模型",
    }
    if existing is None:
        r = call("POST", "/workai/admin/model/providers", provider_body, token)
        step = "create_provider"
    else:
        r = call("PUT", "/workai/admin/model/providers/%s" % existing.get("id"), provider_body, token)
        step = "update_provider"
    steps.append({"step": step, "response": r})
    if r.get("http") != 200 or r.get("code") != 200:
        print("[model-setup] provider 写入失败：", json.dumps(r, ensure_ascii=False)[:400])
        return 1
    provider = r["data"] or {}
    provider_id = provider.get("id")

    models = call("GET", "/workai/admin/model/models?providerId=%s" % provider_id, None, token)
    existing_model = None
    for m in (models.get("data") or []):
        if str(m.get("modelKey")) == MODEL_KEY:
            existing_model = m
            break
    model_body = {
        "providerId": provider_id, "modelKey": MODEL_KEY, "displayName": MODEL_KEY,
        "modelType": "CHAT", "contextLength": 131072, "maxOutput": 4096,
        "isDefault": "1", "status": "1", "remark": "2026-12-25 接入大模型",
    }
    if existing_model is None:
        r = call("POST", "/workai/admin/model/models", model_body, token)
        step = "create_model"
    else:
        r = call("PUT", "/workai/admin/model/models/%s" % existing_model.get("id"), model_body, token)
        step = "update_model"
    steps.append({"step": step, "response": r})
    if r.get("http") != 200 or r.get("code") != 200:
        print("[model-setup] model 写入失败：", json.dumps(r, ensure_ascii=False)[:400])
        return 1
    model = r["data"] or {}
    model_id = model.get("id")

    # 真实连通性测试（页面上的「测试」按钮，会真实请求大模型接口）
    test = call("POST", "/workai/admin/model/models/%s/test" % model_id, {}, token)
    steps.append({"step": "connectivity_test", "response": test})

    out = {
        "task": "D1-12-01",
        "check": "大模型接入配置（AI 模型管理页面对应接口）与真实连通性测试",
        "generatedAt": datetime.datetime.now().astimezone().isoformat(timespec="seconds"),
        "provider": {k: provider.get(k) for k in ("id", "code", "name", "type", "baseUrl", "status")},
        "providerKeyMasked": provider.get("apiKeyMasked"),
        "model": {k: model.get(k) for k in ("id", "providerId", "modelKey", "displayName", "modelType", "status", "isDefault")},
        "steps": steps,
        "assertions": {
            "provider_saved": bool(provider_id),
            "api_key_masked_not_plaintext": bool(provider.get("apiKeyMasked")) and API_KEY not in json.dumps(provider, ensure_ascii=False),
            "model_saved": bool(model_id),
            "connectivity_real_call_ok": bool(isinstance(test.get("data"), dict) and test["data"].get("ok") is True),
        },
        "notCovered": [
            "经内核 Model Gateway（/model-gateway/invoke）的真实调用由单独脚本验证（需重启进程注入 env:// 密钥并过 MODEL 门禁）",
        ],
        "note": "密钥只从环境变量读取并直接写入服务端；本文件不含任何密钥明文。",
    }
    p = ROOT / "evidence" / "D1-12-01" / "model_provider_setup.json"
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(out, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("[model-setup] provider=%s model=%s assertions=%s" % (
        provider_id, model_id, json.dumps(out["assertions"], ensure_ascii=False)))
    reply = (test.get("data") or {}).get("reply")
    if reply:
        print("[model-setup] reply=%s" % str(reply)[:200])
    if test.get("msg"):
        print("[model-setup] test_msg=%s" % str(test.get("msg"))[:300])
    return 0 if all(out["assertions"].values()) else 2


if __name__ == "__main__":
    raise SystemExit(main())
