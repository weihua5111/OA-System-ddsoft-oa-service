#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""GS-02 探针：查询 MODEL 评测门禁与可注册端点条件。"""
from __future__ import annotations

import json
import sys
import urllib.error
import urllib.request

BASE = "http://127.0.0.1:8083"
LOGIN = json.dumps({
    "clientId": "428a8310cd442757ae699df5d894f051", "grantType": "password",
    "tenantId": "000000", "username": "admin", "password": "admin123",
}).encode("utf-8")


def main():
    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=30) as r:
        tok = json.loads(r.read().decode("utf-8"))["data"]["access_token"]

    def call(m, p, b=None):
        d = None if b is None else json.dumps(b, ensure_ascii=False).encode("utf-8")
        h = {"Content-Type": "application/json", "Authorization": "Bearer " + tok}
        rq = urllib.request.Request(BASE + p, data=d, headers=h, method=m)
        try:
            with urllib.request.urlopen(rq, timeout=60) as x:
                return x.status, json.loads(x.read().decode("utf-8", "replace"))
        except urllib.error.HTTPError as e:
            return e.code, json.loads(e.read().decode("utf-8", "replace"))

    for path in ["/evalops/gate?targetType=MODEL&targetVersion=deepseek-v4.1-flash-1214",
                 "/evalops/suites?targetType=MODEL",
                 "/model-gateway/route"]:
        if path.endswith("/route"):
            s, j = call("POST", path, {"capability": "chat", "sensitiveData": False})
        else:
            s, j = call("GET", path)
        print(path, "http", s, "code", j.get("code"), "msg", j.get("msg"))
        print("  data=", json.dumps(j.get("data"), ensure_ascii=False)[:900])


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    main()
