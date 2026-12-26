#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""用真实大模型跑一次业务链路（旧 /workai 对话入口，走环境变量配置的厂商目录）。

只读证据：记录模型列表、流式响应中的真实文本与耗时；不落任何密钥。
"""
from __future__ import annotations

import datetime
import json
import pathlib
import time
import urllib.error
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[2]
BASE = "http://127.0.0.1:8083"
LOGIN_BODY = json.dumps({
    "clientId": "428a8310cd442757ae699df5d894f051",
    "grantType": "password", "tenantId": "000000",
    "username": "admin", "password": "admin123",
}).encode("utf-8")


def login() -> str:
    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN_BODY,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=20) as r:
        return json.loads(r.read().decode("utf-8"))["data"]["access_token"]


def get(path: str, token: str) -> dict:
    req = urllib.request.Request(BASE + path, headers={"Authorization": "Bearer " + token}, method="GET")
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            j = json.loads(r.read().decode("utf-8", "replace"))
        return {"http": r.status, "code": j.get("code"), "msg": j.get("msg"), "data": j.get("data")}
    except urllib.error.HTTPError as e:
        return {"http": e.code, "code": None, "msg": e.read().decode("utf-8", "replace")[:300], "data": None}


def chat_stream(content: str, token: str, max_seconds: float = 90.0) -> dict:
    body = json.dumps({"content": content, "conversationId": "compat-probe"},
                      ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(BASE + "/workai/chat/stream", data=body, method="POST",
                                 headers={"Content-Type": "application/json",
                                          "Authorization": "Bearer " + token,
                                          "Accept": "text/event-stream"})
    t0 = time.perf_counter()
    chunks: list[str] = []
    status = 0
    try:
        with urllib.request.urlopen(req, timeout=max_seconds) as r:
            status = r.status
            deadline = time.time() + max_seconds
            while time.time() < deadline:
                line = r.readline()
                if not line:
                    break
                text = line.decode("utf-8", "replace").strip()
                if text:
                    chunks.append(text)
                if len("".join(chunks)) > 20000:
                    break
    except Exception as e:  # noqa: BLE001
        return {"http": status, "error": "%s: %s" % (type(e).__name__, e),
                "elapsedMs": round((time.perf_counter() - t0) * 1000, 1), "raw": "".join(chunks)[:600]}
    raw = "\n".join(chunks)
    text_parts: list[str] = []
    for line in chunks:
        if not line.startswith("data:"):
            continue
        payload = line[5:].strip()
        if not payload or payload == "[DONE]":
            continue
        try:
            j = json.loads(payload)
        except ValueError:
            text_parts.append(payload)
            continue
        if isinstance(j, dict):
            for key in ("delta", "content", "text", "reply", "answer"):
                v = j.get(key)
                if isinstance(v, str) and v:
                    text_parts.append(v)
            if j.get("error"):
                text_parts.append("ERROR:" + str(j.get("error")))
    return {"http": status, "elapsedMs": round((time.perf_counter() - t0) * 1000, 1),
            "rawHead": raw[:600], "reply": "".join(text_parts)[:400], "events": len(chunks)}


def main() -> int:
    token = login()
    models = get("/workai/models", token)
    model_rows = models.get("data") or []
    chat = chat_stream("请用一句话回答：1+1 等于几？", token)
    out = {
        "task": "D1-12-01",
        "check": "真实大模型对话链路（环境变量配置的厂商目录 → /workai/chat/stream）",
        "generatedAt": datetime.datetime.now().astimezone().isoformat(timespec="seconds"),
        "models": model_rows,
        "chat": chat,
        "assertions": {
            "models_available": bool(model_rows),
            "stream_http_200": chat.get("http") == 200,
            "real_reply_non_empty": bool(chat.get("reply") or chat.get("rawHead")),
            "no_error_event": "ERROR:" not in str(chat.get("reply") or ""),
        },
        "note": "reply 为流式响应中提取的真实文本；不含密钥与凭据。",
    }
    p = ROOT / "evidence" / "D1-12-01" / "live_model_chat.json"
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(out, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("[model-chat] models=%d assertions=%s" % (
        len(model_rows), json.dumps(out["assertions"], ensure_ascii=False)))
    print("[model-chat] reply=%s" % str(chat.get("reply"))[:200])
    if not chat.get("reply"):
        print("[model-chat] rawHead=%s" % str(chat.get("rawHead"))[:300])
    return 0 if all(out["assertions"].values()) else 2


if __name__ == "__main__":
    raise SystemExit(main())
