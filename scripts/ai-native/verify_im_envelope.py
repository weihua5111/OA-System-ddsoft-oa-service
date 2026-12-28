#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""IM Outbox 事件信封真实运行验证（D2-06-07 边界收口）。

在独立端口 8098 启动同一构建产物，调用 /action/invoke(im.reply.draft) 触发
ActionGateway 审计摘要事件，再核对 sys_event_outbox 中新增 D2ImReplyDrafted
记录的 eventId 与信封字段，证明 EventBackboneActionService.doPublish 的统一补齐生效。
结果写入 evidence/D2-06-07/e_trace_envelope.json。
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

import psycopg2

ROOT = Path(__file__).resolve().parents[2]
JAR = ROOT / "flowengine-server/target/flowengine-server.jar"
OUT = ROOT / "evidence/D2-06-07/e_trace_envelope.json"
PORT = 8098
BASE = f"http://127.0.0.1:{PORT}"
LOGIN = json.dumps({
    "clientId": "428a8310cd442757ae699df5d894f051",
    "grantType": "password", "tenantId": "000000",
    "username": "admin", "password": "admin123",
}).encode("utf-8")
ENVELOPE = ["eventId", "event", "occurredAt", "tenantId", "aggregateId", "correlationId"]


def call(path: str, token: str | None = None, body: dict | None = None, timeout: int = 30) -> dict:
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(BASE + path,
                                 data=json.dumps(body, ensure_ascii=False).encode("utf-8") if body else None,
                                 headers=headers, method="POST" if body else "GET")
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


def kill_listeners(port: int, pid: int | None) -> None:
    try:
        out = subprocess.check_output(["netstat", "-ano", "-p", "tcp"], stderr=subprocess.DEVNULL)
        for line in out.decode("gbk", "replace").splitlines():
            if f":{port} " in line and "LISTENING" in line:
                parts = line.split()
                if parts and parts[-1].isdigit() and int(parts[-1]) != pid:
                    subprocess.run(["taskkill", "/PID", parts[-1], "/T", "/F"],
                                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    except Exception:
        pass


import subprocess


def main() -> int:
    password = os.environ.get("PGPASSWORD") or os.environ.get("D2_PG_PASSWORD")
    if not password:
        print("缺少 PGPASSWORD / D2_PG_PASSWORD", file=sys.stderr)
        return 2
    conn = psycopg2.connect(host="127.0.0.1", port=5432, dbname="postgres",
                            user="postgres", password=password)
    cur = conn.cursor()
    cur.execute("SELECT COALESCE(MAX(outbox_id), 0) FROM sys_event_outbox")
    before_id = cur.fetchone()[0]
    conn.commit()

    env = os.environ.copy()
    env.update({"SPRING_PROFILES_ACTIVE": "dev", "SERVER_PORT": str(PORT)})
    log_path = OUT.parent / "envelope-run.log"
    log_path.parent.mkdir(parents=True, exist_ok=True)
    log_file = log_path.open("w", encoding="utf-8")
    proc = subprocess.Popen(["java", "-jar", str(JAR)], cwd=str(ROOT), env=env,
                            stdout=log_file, stderr=subprocess.STDOUT)
    try:
        ready = False
        for _ in range(150):
            try:
                req = urllib.request.Request(BASE + "/auth/login", data=LOGIN,
                                             headers={"Content-Type": "application/json"}, method="POST")
                urllib.request.urlopen(req, timeout=2).read()
                ready = True
                break
            except urllib.error.HTTPError:
                ready = True
                break
            except Exception:
                time.sleep(1)
        if not ready:
            raise RuntimeError(f"实例 {PORT} 启动超时，见 {log_path}")
        req = urllib.request.Request(BASE + "/auth/login", data=LOGIN,
                                     headers={"Content-Type": "application/json"}, method="POST")
        token = json.loads(urllib.request.urlopen(req, timeout=15).read())["data"]["access_token"]
        res = call("/action/invoke", token, {
            "action": "im.reply.draft",
            "args": {"sessionId": "1_3", "content": "Outbox envelope 真实验证"},
            "requestKey": "envelope-check-" + str(time.time()),
            "agent": True,
        }, timeout=60)
        cur.execute("SELECT outbox_id, event_id, event_type, payload, correlation_id, created_at "
                    "FROM sys_event_outbox WHERE outbox_id > %s AND event_type='D2ImReplyDrafted' "
                    "ORDER BY outbox_id", (before_id,))
        rows = cur.fetchall()
        matched = 0
        digest_only = 0
        details = []
        for oid, eid, etype, payload, cid, created in rows:
            p = payload if isinstance(payload, dict) else json.loads(payload or "{}")
            ok = p.get("eventId") == eid and all(k in p for k in ENVELOPE) \
                and isinstance(p.get("body"), dict)
            matched += int(ok)
            digest_only += int(not ok)
            details.append({"outboxId": oid, "eventId": eid, "envelope": ok,
                            "bodyKeys": sorted((p.get("body") or {}).keys())})
        passed = res["http"] == 200 and (res["body"].get("data") or {}).get("status") == "SUCCESS" \
            and matched > 0 and digest_only == 0
        report = {
            "task": "D2-06-07", "check": "E-TRACE-ENVELOPE",
            "status": "passed" if passed else "failed",
            "verifiedAt": datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=8))).isoformat(timespec="seconds"),
            "invokeHttp": res["http"], "invokeStatus": (res["body"].get("data") or {}).get("status"),
            "newEvents": len(rows), "envelopeMatched": matched, "digestOnly": digest_only,
            "envelopeFields": ENVELOPE, "details": details,
            "measurement": "独立 8098 实例真实调用 /action/invoke(im.reply.draft) 后核对 PostgreSQL sys_event_outbox 新增记录",
            "note": "EventBackboneActionService.doPublish 统一补齐信封，历史修复前非信封记录保留为基线不改写业务库",
        }
        OUT.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(json.dumps(report, ensure_ascii=False, indent=2))
        return 0 if passed else 1
    finally:
        proc.terminate()
        try:
            proc.wait(timeout=10)
        except subprocess.TimeoutExpired:
            pass
        kill_listeners(PORT, proc.pid)
        log_file.close()
        conn.close()


if __name__ == "__main__":
    sys.exit(main())
