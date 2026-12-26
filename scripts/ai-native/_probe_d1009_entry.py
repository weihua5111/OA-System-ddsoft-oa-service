#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D10-09-01：刷新「已完成入口可见 / 未完成入口不可见」的真实 HTTP 探测产物。

背景：evidence/D10-09-01/e_e2e.json 是 2026-12-24 23:22 服务不可用期间写下的自述，
没有实际请求记录。本脚本在 8083 在线时真实执行两次请求并把实测结果写回：
  - 已完成入口 `/d8/content/list`：带 Bearer 应 200/code=200，无 token 应 401/403；
  - 未完成入口 `/d10/not-implemented-feature-entry`：应 404（不可见）。
只改写 e_e2e.json 这一个产物，不动 summary.json 的判级字段。
"""
from __future__ import annotations

import datetime as dt
import json
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "evidence" / "D10-09-01" / "e_e2e.json"
BASE = "http://127.0.0.1:8083"
LOGIN_BODY = json.dumps({
    "clientId": "428a8310cd442757ae699df5d894f051",
    "grantType": "password", "tenantId": "000000",
    "username": "admin", "password": "admin123",
}).encode("utf-8")

VISIBLE = "/d8/content/list"
HIDDEN = "/d10/not-implemented-feature-entry"


def login() -> str:
    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN_BODY,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=8) as r:
        return json.loads(r.read().decode("utf-8"))["data"]["access_token"]


def call(path: str, token: str | None) -> dict:
    headers = {"Authorization": "Bearer " + token} if token else {}
    req = urllib.request.Request(BASE + path, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=8) as r:
            body = r.read().decode("utf-8", "replace")
            try:
                code = json.loads(body).get("code")
            except ValueError:
                code = None
            return {"http": r.status, "code": code, "bytes": len(body)}
    except urllib.error.HTTPError as e:
        return {"http": e.code, "code": None, "bytes": 0}
    except Exception as e:  # noqa: BLE001
        return {"http": 0, "code": None, "error": type(e).__name__, "bytes": 0}


def main() -> int:
    token = login()
    visible_auth = call(VISIBLE, token)
    visible_anon = call(VISIBLE, None)
    hidden_auth = call(HIDDEN, token)

    assertions = {
        "live_entry_visible": visible_auth["http"] == 200 and visible_auth["code"] == 200,
        "live_entry_rejects_anonymous": visible_anon["http"] in (401, 403),
        "unfinished_entry_hidden": hidden_auth["http"] == 404,
    }
    payload = {
        "task": "D10-09-01",
        "check": "E-E2E",
        "status": "passed" if all(assertions.values()) else "failed",
        "timestamp": dt.datetime.now().astimezone().isoformat(timespec="seconds"),
        "endpoint": VISIBLE,
        "hiddenProbe": HIDDEN,
        "authenticated": visible_auth,
        "unauthenticated": visible_anon,
        "hidden": hidden_auth,
        "assertions": assertions,
        "measurement": "8083 在线服务真实 HTTP 探测：已完成入口带 Bearer 可见、匿名被拒、"
                       "未完成入口 404 不可见（本次为实测值，非自述）",
    }
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(payload, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("[d1009-probe] %s" % json.dumps(assertions, ensure_ascii=False))
    print("[d1009-probe] visible=%s anon=%s hidden=%s"
          % (visible_auth, visible_anon, hidden_auth))
    return 0 if payload["status"] == "passed" else 1


if __name__ == "__main__":
    raise SystemExit(main())
