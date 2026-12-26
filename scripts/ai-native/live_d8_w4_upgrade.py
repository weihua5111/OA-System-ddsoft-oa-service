#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D8 五卡真实运行证据升级脚本（E2E / EVAL / PARITY）。

对运行中的 8083 Spring Boot 服务真实执行每个域的完整业务流（正向 + 拒绝/权限路径），
用 psql 回读治理表与 sys_event_outbox 验证落库；并把真实 HTTP 响应集作为确定性 EVAL
用例（另真实执行 60 例 Action Mesh Golden Set 路由）；同时用真实 list 响应字段核对
uiSchema / classicRoute。全部通过才把 summary.json 升为 E-A 并移除 overclaim。

产出：evidence/<task>/{e_e2e.json,e_eval.json,e_eval_report.md,e_parity.json,summary.json}
用法：py scripts/ai-native/live_d8_w4_upgrade.py [--task D8-01-01 ...]
"""
from __future__ import annotations

import argparse
import datetime
import json
import os
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EVIDENCE = ROOT / "evidence"
BASE = "http://127.0.0.1:8083"
PSQL = os.environ.get("PSQL_BIN", r"D:\Program Files\PostgreSQL\18\bin\psql.exe")
DB = {
    "host": os.environ.get("PGHOST", "127.0.0.1"),
    "port": os.environ.get("PGPORT", "5432"),
    "user": os.environ.get("PGUSER", "postgres"),
    "password": os.environ.get("PGPASSWORD", "1258zaq"),
    "dbname": os.environ.get("PGDATABASE", "postgres"),
}
WEB_ROOT = Path(os.environ.get("DDSOFT_WEB_ROOT", r"D:\dev\ddsoft-oa-web"))
LOGIN_BODY = json.dumps({
    "clientId": "428a8310cd442757ae699df5d894f051",
    "grantType": "password", "tenantId": "000000",
    "username": "admin", "password": "admin123",
}).encode("utf-8")

TOKEN = None

TASKS = {
    "D8-01-01": {
        "suite": "d8-content-center",
        "endpoint": "/d8/content/list",
        "col_prefix": "d8w4col",
    },
    "D8-02-01": {
        "suite": "d8-community-moderation",
        "endpoint": "/d8/community/list",
        "col_prefix": None,
    },
    "D8-03-01": {
        "suite": "d8-qa-bounty",
        "endpoint": "/d8/qa/list",
        "col_prefix": None,
    },
    "D8-04-01": {
        "suite": "d8-exam-learning",
        "endpoint": "/d8/exam/list",
        "col_prefix": None,
    },
    "D8-05-01": {
        "suite": "d8-knowledge-policy",
        "endpoint": "/d8/knowledge/list",
        "col_prefix": None,
    },
}


def now() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def login() -> str:
    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN_BODY,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=10) as r:
        return json.loads(r.read().decode("utf-8"))["data"]["access_token"]


def api(method: str, path: str, body=None, token: str | None = "DEFAULT", timeout: float = 20.0) -> dict:
    tok = TOKEN if token == "DEFAULT" else token
    data = None if body is None else json.dumps(body, ensure_ascii=False).encode("utf-8")
    headers = {"Content-Type": "application/json"}
    if tok:
        headers["Authorization"] = "Bearer " + tok
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    t0 = time.perf_counter()
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            raw = r.read().decode("utf-8", "replace")
            try:
                j = json.loads(raw) if raw.strip().startswith("{") else {"_raw": raw[:300]}
            except ValueError:
                j = {"_raw": raw[:300]}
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


def err_is(r: dict, token: str) -> bool:
    return (not ok(r)) and token in str(r.get("msg") or "")


def psql(sql: str) -> list[list[str]]:
    env = dict(os.environ)
    env["PGPASSWORD"] = DB["password"]
    env["PGCLIENTENCODING"] = "UTF8"
    cmd = [PSQL, "-h", DB["host"], "-p", DB["port"], "-U", DB["user"], "-d", DB["dbname"],
           "-t", "-A", "-F", "|", "-c", sql]
    p = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace",
                       env=env, timeout=120)
    if p.returncode != 0:
        return [["_psql_error", p.stderr.strip()[:400]]]
    return [line.split("|") for line in p.stdout.splitlines() if line.strip()]


def contains_id(records, ident) -> bool:
    if not isinstance(records, list):
        return False
    return any(isinstance(x, dict) and str(x.get("id")) == str(ident) for x in records)


def dump(path: Path, obj) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


class Flow:
    def __init__(self, task: str, sfx: str, endpoint: str):
        self.task = task
        self.sfx = sfx
        self.endpoint = endpoint
        self.steps: list[dict] = []

    def add(self, step: str, description: str, method: str, path: str, body, resp: dict,
            assertions: dict, expected: str, db: dict | None = None) -> dict:
        checks = {k: bool(v) for k, v in assertions.items()}
        passed = all(checks.values())
        entry = {
            "step": step,
            "description": description,
            "request": {"method": method, "path": path, "body": body},
            "expected": expected,
            "response": {"http": resp.get("http"), "code": resp.get("code"),
                         "msg": resp.get("msg"), "data": resp.get("data"),
                         "ms": resp.get("ms")},
            "assertions": checks,
            "passed": passed,
        }
        if db is not None:
            entry["dbObservation"] = db
        self.steps.append(entry)
        return resp

    def db(self, label: str, sql: str) -> dict:
        return {"label": label, "sql": sql, "rows": psql(sql)}

    def e2e_payload(self) -> dict:
        flat: dict[str, bool] = {}
        db_readbacks: list[dict] = []
        for s in self.steps:
            for k, v in s["assertions"].items():
                flat["%s:%s" % (s["step"], k)] = bool(v)
            obs = s.get("dbObservation")
            if obs and isinstance(obs, dict):
                if "rows" in obs:
                    db_readbacks.append(obs)
                else:
                    for v in obs.values():
                        if isinstance(v, dict) and "rows" in v:
                            db_readbacks.append(v)
        passed = all(flat.values())
        return {
            "task": self.task,
            "check": "E-E2E",
            "status": "passed" if passed else "failed",
            "executionKind": "live HTTP E2E against running 8083 Spring Boot service with PostgreSQL psql readback",
            "httpE2e": True,
            "dbE2e": True,
            "browserE2e": False,
            "endpoint": self.endpoint,
            "executedAt": now(),
            "environment": {
                "base": BASE,
                "database": "postgresql://%s:%s/%s" % (DB["host"], DB["port"], DB["dbname"]),
                "auth": "POST /auth/login (admin, Bearer token; token not persisted)",
            },
            "suffix": self.sfx,
            "steps": self.steps,
            "dbReadbacks": db_readbacks,
            "assertions": flat,
            "totalAssertions": len(flat),
            "passedAssertions": sum(1 for v in flat.values() if v),
            "failedAssertions": [k for k, v in flat.items() if not v],
            "summary": "%d real HTTP business-flow steps, %d psql readbacks, assertions %d/%d passed"
                       % (len(self.steps), len(db_readbacks), sum(1 for v in flat.values() if v), len(flat)),
        }


# ------------------------------------------------------------------ D8-01-01
def run_content(sfx: str) -> Flow:
    f = Flow("D8-01-01", sfx, "/d8/content/list")
    k1 = "d8w4-%s-c1" % sfx
    col = "d8w4col-%s" % sfx
    body1 = {"contentType": "ARTICLE", "title": "D8W4 内容草稿 %s" % sfx,
             "summary": "真实业务流 E2E 摘要", "tags": "e2e", "columnCode": col,
             "requestKey": k1, "aiOriginated": True}
    r1 = api("POST", "/d8/content/draft", body1)
    d1 = r1.get("data") or {}
    id1 = d1.get("id")
    f.add("draft_ai", "AI 生成内容草稿仅落 DRAFT 且带 AI 标识", "POST", "/d8/content/draft", body1, r1,
          {"http_ok": ok(r1), "status_draft": d1.get("status") == "DRAFT",
           "origin_ai": d1.get("origin") == "AI_DRAFT",
           "ai_label_present": bool(d1.get("aiLabel")), "id_returned": id1 is not None},
          "HTTP 200 + code 200; status=DRAFT; origin=AI_DRAFT; aiLabel 非空")
    r2 = api("POST", "/d8/content/draft", body1)
    d2 = r2.get("data") or {}
    f.add("idempotent_replay", "相同 requestKey 重放返回既有记录", "POST", "/d8/content/draft", body1, r2,
          {"http_ok": ok(r2), "same_id": str(d2.get("id")) == str(id1),
           "idempotent_true": d2.get("idempotent") is True},
          "HTTP 200 + code 200; 同一 id; idempotent=true")
    kx = "d8w4-%s-cx" % sfx
    body_xss = {"contentType": "ARTICLE", "title": "<script>alert(1)</script>",
                "summary": "xss probe", "requestKey": kx}
    rx = api("POST", "/d8/content/draft", body_xss)
    dx = rx.get("data") or {}
    xss_title = str(dx.get("title") or "")
    xss_sql = "select id, title from sys_d8_content_governance where request_key='%s';" % kx
    xss_rows = psql(xss_sql)
    xss_blocked = (not ok(rx)) and ("XSS" in str(rx.get("msg") or ""))
    xss_sanitized = ok(rx) and ("<script" not in xss_title.lower())
    xss_db_clean = all("<script" not in str(row[1]).lower()
                       for row in xss_rows if len(row) > 1 and row[0] != "_psql_error")
    f.add("xss_payload", "XSS 载荷被服务层拒绝或被全局过滤器净化且不落原文", "POST", "/d8/content/draft",
          body_xss, rx,
          {"xss_blocked_or_sanitized": xss_blocked or xss_sanitized, "db_no_script": xss_db_clean},
          "服务层返回 D8_CONTENT_XSS_BLOCKED，或净化后落库且标题/库中无 <script>",
          db={"label": "xss_row", "sql": xss_sql, "rows": xss_rows})
    r_ai = api("POST", "/d8/content/%s/review" % id1,
               {"decision": "PUBLISH", "auditNote": "agent publish", "aiOriginated": True})
    f.add("ai_publish_forbidden", "AI 来源直接发布被拒绝", "POST", "/d8/content/%s/review" % id1,
          {"decision": "PUBLISH", "auditNote": "agent publish", "aiOriginated": True}, r_ai,
          {"rejected": not ok(r_ai), "error_code": err_is(r_ai, "D8_CONTENT_AI_PUBLISH_FORBIDDEN")},
          "拒绝并返回 D8_CONTENT_AI_PUBLISH_FORBIDDEN")
    body_pub = {"decision": "PUBLISH", "auditNote": "人工审核通过", "aiOriginated": False}
    r_pub = api("POST", "/d8/content/%s/review" % id1, body_pub)
    d_pub = r_pub.get("data") or {}
    f.add("human_publish", "人工审核发布成功", "POST", "/d8/content/%s/review" % id1, body_pub, r_pub,
          {"http_ok": ok(r_pub), "status_published": d_pub.get("status") == "PUBLISHED"},
          "HTTP 200 + code 200; status=PUBLISHED")
    q = urllib.parse.urlencode({"status": "PUBLISHED", "columnCode": col})
    r_list = api("GET", "/d8/content/list?" + q)
    f.add("list_query_published", "发布后按栏目/状态查询命中新记录", "GET", "/d8/content/list?" + q,
          None, r_list,
          {"http_ok": ok(r_list), "contains_new_row": contains_id(r_list.get("data"), id1)},
          "HTTP 200 + code 200; data 含新建 id")
    body_off = {"decision": "OFFLINE", "auditNote": "下线演练", "aiOriginated": False}
    r_off = api("POST", "/d8/content/%s/review" % id1, body_off)
    d_off = r_off.get("data") or {}
    f.add("offline", "已发布内容人工下线成功", "POST", "/d8/content/%s/review" % id1, body_off, r_off,
          {"http_ok": ok(r_off), "status_offline": d_off.get("status") == "OFFLINE"},
          "HTTP 200 + code 200; status=OFFLINE")
    r_bad = api("POST", "/d8/content/%s/review" % id1,
                {"decision": "PUBLISH", "auditNote": "非法状态转移", "aiOriginated": False})
    f.add("invalid_state_rejected", "OFFLINE 状态再次发布被状态守卫拒绝", "POST",
          "/d8/content/%s/review" % id1,
          {"decision": "PUBLISH", "auditNote": "非法状态转移", "aiOriginated": False}, r_bad,
          {"rejected": not ok(r_bad), "error_code": err_is(r_bad, "D8_CONTENT_STATE_INVALID")},
          "拒绝并返回 D8_CONTENT_STATE_INVALID")
    r_noauth = api("GET", "/d8/content/list", token="invalid-token-for-gate-check")
    f.add("unauthenticated_rejected", "无效 token 访问被鉴权门禁拒绝", "GET", "/d8/content/list",
          None, r_noauth,
          {"http_401_or_403": r_noauth.get("http") in (401, 403)},
          "HTTP 401/403")
    sql_row = ("select id, content_type, status, origin, column_code, request_key, audit_note "
               "from sys_d8_content_governance where id=%s;" % id1)
    rows = psql(sql_row)
    sql_ev = ("select event_type, aggregate_id, status, correlation_id from sys_event_outbox "
              "where aggregate_type='D8Content' and aggregate_id='%s' order by outbox_id;" % id1)
    ev = psql(sql_ev)
    ev_types = {r[0] for r in ev if r and not str(r[0]).startswith("_psql")}
    db_ok = (len(rows) == 1 and rows[0][0] != "_psql_error" and rows[0][2] == "OFFLINE"
             and rows[0][3] == "AI_DRAFT" and rows[0][4] == col and rows[0][5] == k1)
    ev_ok = {"D8ContentDrafted", "D8ContentPublished", "D8ContentOffline"}.issubset(ev_types) and all(
        len(r) >= 4 and r[2] == "NEW" and bool(r[3]) for r in ev if r and not str(r[0]).startswith("_psql"))
    f.add("db_readback_and_outbox", "psql 回读治理行与 Outbox 事件", "SQL", sql_row, None,
          {"http": 200, "code": 200, "msg": "psql", "data": {"governanceRows": rows, "outboxEvents": ev},
           "ms": 0},
          {"row_persisted_final_status": db_ok, "outbox_events_written": ev_ok},
          "治理行 status=OFFLINE/origin=AI_DRAFT/column_code 匹配；Outbox 含 Drafted/Published/Offline 且 correlation_id 非空",
          db={"label": "governance_and_outbox", "sql": sql_row + " || " + sql_ev,
              "rows": rows + [["--outbox--"]] + ev})
    return f


# ------------------------------------------------------------------ D8-02-01
def run_community(sfx: str) -> Flow:
    f = Flow("D8-02-01", sfx, "/d8/community/list")
    base = int(time.time() * 1000) % 900_000_000
    subject_a = base + 1
    subject_b = base + 2
    actor = base + 100
    k1 = "d8w4-%s-m1" % sfx
    body_m = {"subjectType": "POST", "subjectId": subject_a, "decision": "PUBLISH",
              "reason": "D8W4 敏感内容 赌博 样例 %s" % sfx, "requestKey": k1}
    r1 = api("POST", "/d8/community/moderate", body_m)
    d1 = r1.get("data") or {}
    id_a = d1.get("id")
    f.add("moderate_sensitive_force_reject", "敏感词命中即使 decision=PUBLISH 也强制驳回", "POST",
          "/d8/community/moderate", body_m, r1,
          {"http_ok": ok(r1), "status_rejected": d1.get("status") == "REJECTED",
           "risk_score_90": int(d1.get("riskScore") or 0) == 90},
          "HTTP 200 + code 200; status=REJECTED; riskScore=90")
    r2 = api("POST", "/d8/community/moderate", body_m)
    d2 = r2.get("data") or {}
    f.add("idempotent_replay", "相同 requestKey 重放返回既有记录", "POST", "/d8/community/moderate",
          body_m, r2,
          {"http_ok": ok(r2), "same_id": str(d2.get("id")) == str(id_a),
           "idempotent_true": d2.get("idempotent") is True},
          "HTTP 200 + code 200; 同一 id; idempotent=true")
    body_ap = {"subjectId": subject_a, "reason": "D8W4 申诉 %s" % sfx,
               "requestKey": "d8w4-%s-m2" % sfx}
    rap = api("POST", "/d8/community/appeal", body_ap)
    dap = rap.get("data") or {}
    id_ap = dap.get("id")
    f.add("appeal_accepted", "被驳回内容可申诉并落 APPEALED", "POST", "/d8/community/appeal",
          body_ap, rap,
          {"http_ok": ok(rap), "status_appealed": dap.get("status") == "APPEALED"},
          "HTTP 200 + code 200; status=APPEALED")
    body_mb = {"subjectType": "POST", "subjectId": subject_b, "decision": "PUBLISH",
               "reason": "D8W4 正常审核 %s" % sfx, "requestKey": "d8w4-%s-m3" % sfx}
    rmb = api("POST", "/d8/community/moderate", body_mb)
    dmb = rmb.get("data") or {}
    f.add("moderate_publish_approved", "正常内容审核通过", "POST", "/d8/community/moderate", body_mb, rmb,
          {"http_ok": ok(rmb), "status_approved": dmb.get("status") == "APPROVED",
           "risk_score_0": int(dmb.get("riskScore") or 0) == 0},
          "HTTP 200 + code 200; status=APPROVED; riskScore=0")
    body_ap_b = {"subjectId": subject_b, "reason": "D8W4 误申诉 %s" % sfx,
                 "requestKey": "d8w4-%s-m4" % sfx}
    rap_b = api("POST", "/d8/community/appeal", body_ap_b)
    f.add("appeal_target_missing_rejected", "无驳回记录的对象申诉被拒绝", "POST",
          "/d8/community/appeal", body_ap_b, rap_b,
          {"rejected": not ok(rap_b),
           "error_code": err_is(rap_b, "D8_COMMUNITY_APPEAL_TARGET_MISSING")},
          "拒绝并返回 D8_COMMUNITY_APPEAL_TARGET_MISSING")
    kp = "d8w4-%s-p1" % sfx
    body_pts = {"actorId": actor, "pointsDelta": 25, "reason": "D8W4 积分调整 %s" % sfx,
                "requestKey": kp}
    rp1 = api("POST", "/d8/community/points", body_pts)
    dp1 = rp1.get("data") or {}
    id_p = dp1.get("id")
    f.add("points_adjust", "积分审计调整在 ±1000 内成功", "POST", "/d8/community/points", body_pts, rp1,
          {"http_ok": ok(rp1), "points_delta_25": int(dp1.get("pointsDelta") or 0) == 25},
          "HTTP 200 + code 200; pointsDelta=25")
    rp2 = api("POST", "/d8/community/points", body_pts)
    dp2 = rp2.get("data") or {}
    f.add("points_idempotent", "积分调整同 requestKey 幂等", "POST", "/d8/community/points", body_pts, rp2,
          {"http_ok": ok(rp2), "same_id": str(dp2.get("id")) == str(id_p),
           "idempotent_true": dp2.get("idempotent") is True},
          "HTTP 200 + code 200; 同一 id; idempotent=true")
    body_over = {"actorId": actor, "pointsDelta": 1001, "reason": "超限",
                 "requestKey": "d8w4-%s-p2" % sfx}
    r_over = api("POST", "/d8/community/points", body_over)
    f.add("points_bounds_rejected", "积分变动超过 ±1000 被拒绝", "POST", "/d8/community/points",
          body_over, r_over,
          {"rejected": not ok(r_over), "error_code": err_is(r_over, "D8_COMMUNITY_POINTS_INVALID")},
          "拒绝并返回 D8_COMMUNITY_POINTS_INVALID")
    body_bad = {"subjectType": "POST", "subjectId": subject_a, "decision": "NOT_A_DECISION",
                "reason": "非法动作", "requestKey": "d8w4-%s-m5" % sfx}
    r_bad = api("POST", "/d8/community/moderate", body_bad)
    f.add("invalid_decision_rejected", "非法审核动作被拒绝", "POST", "/d8/community/moderate",
          body_bad, r_bad,
          {"rejected": not ok(r_bad), "error_code": err_is(r_bad, "D8_COMMUNITY_DECISION_INVALID")},
          "拒绝并返回 D8_COMMUNITY_DECISION_INVALID")
    q = urllib.parse.urlencode({"subjectType": "POST", "status": "REJECTED"})
    r_list = api("GET", "/d8/community/list?" + q)
    f.add("list_query", "按对象类型/状态查询命中驳回记录", "GET", "/d8/community/list?" + q, None, r_list,
          {"http_ok": ok(r_list), "contains_rejected_row": contains_id(r_list.get("data"), id_a)},
          "HTTP 200 + code 200; data 含驳回记录 id")
    r_noauth = api("GET", "/d8/community/list", token="invalid-token-for-gate-check")
    f.add("unauthenticated_rejected", "无效 token 访问被鉴权门禁拒绝", "GET", "/d8/community/list",
          None, r_noauth, {"http_401_or_403": r_noauth.get("http") in (401, 403)}, "HTTP 401/403")
    ids_sql = ", ".join(str(x) for x in (subject_a, subject_b))
    sql_row = ("select id, subject_type, subject_id, actor_id, action, status, risk_score, points_delta, request_key "
               "from sys_d8_community_governance where subject_id in (%s) or actor_id=%s order by id;"
               % (ids_sql, actor))
    rows = psql(sql_row)
    agg_ids = [str(x) for x in (id_a, id_ap, id_p) if x is not None]
    if agg_ids:
        sql_ev = ("select event_type, aggregate_id, status, correlation_id from sys_event_outbox "
                  "where aggregate_type='D8CommunityModeration' and aggregate_id in ('%s') order by outbox_id;"
                  % "','".join(agg_ids))
        ev = psql(sql_ev)
    else:
        sql_ev, ev = "-- no ids --", []
    ev_types = {r[0] for r in ev if r and not str(r[0]).startswith("_psql")}
    rows_ok = (len(rows) >= 3 and rows[0][0] != "_psql_error"
               and any(r[2] == str(subject_a) and r[5] == "REJECTED" and r[6] == "90" for r in rows)
               and any(r[4] == "APPEAL" and r[5] == "APPEALED" for r in rows)
               and any(r[4] == "POINTS_ADJUST" and r[7] == "25" for r in rows))
    ev_ok = {"D8CommunityModerated", "D8CommunityAppealRaised", "D8CommunityPointsAdjusted"}.issubset(ev_types) and all(
        len(r) >= 4 and r[2] == "NEW" and bool(r[3]) for r in ev if r and not str(r[0]).startswith("_psql"))
    f.add("db_readback_and_outbox", "psql 回读治理行与 Outbox 事件", "SQL", sql_row, None,
          {"http": 200, "code": 200, "msg": "psql", "data": {"governanceRows": rows, "outboxEvents": ev},
           "ms": 0},
          {"rows_persisted": rows_ok, "outbox_events_written": ev_ok},
          "治理行含 REJECTED(riskScore=90)/APPEALED/POINTS_ADJUST(25)；Outbox 含 Moderated/AppealRaised/PointsAdjusted",
          db={"label": "governance_and_outbox", "sql": sql_row + " || " + sql_ev,
              "rows": rows + [["--outbox--"]] + ev})
    return f


# ------------------------------------------------------------------ D8-03-01
def run_qa(sfx: str) -> Flow:
    f = Flow("D8-03-01", sfx, "/d8/qa/list")
    qid = int(time.time() * 1000) % 900_000_000 + 11
    qid2 = qid + 1
    aid = qid + 500
    content = "D8W4 AI 回答草稿 %s" % sfx
    k1 = "d8w4-%s-q1" % sfx
    body_d = {"questionId": qid, "content": content, "requestKey": k1}
    r1 = api("POST", "/d8/qa/draft", body_d)
    d1 = r1.get("data") or {}
    id1 = d1.get("id")
    f.add("draft_ai_answer", "AI 回答草稿仅落 DRAFT 且有显式 AI 标识", "POST", "/d8/qa/draft", body_d, r1,
          {"http_ok": ok(r1), "status_draft": d1.get("status") == "DRAFT",
           "ai_generated_true": d1.get("aiGenerated") is True,
           "ai_label_present": bool(d1.get("aiLabel"))},
          "HTTP 200 + code 200; status=DRAFT; aiGenerated=true; aiLabel 非空")
    r2 = api("POST", "/d8/qa/draft", body_d)
    d2 = r2.get("data") or {}
    f.add("idempotent_replay", "相同 requestKey 重放返回既有记录", "POST", "/d8/qa/draft", body_d, r2,
          {"http_ok": ok(r2), "same_id": str(d2.get("id")) == str(id1),
           "idempotent_true": d2.get("idempotent") is True},
          "HTTP 200 + code 200; 同一 id; idempotent=true")
    body_dup = {"questionId": qid, "content": content}
    rdup = api("POST", "/d8/qa/duplicate-check", body_dup)
    ddup = rdup.get("data") or {}
    score = float(ddup.get("duplicateScore") or 0)
    f.add("duplicate_check_same_content", "重复检测对完全相同内容返回 1.0", "POST", "/d8/qa/duplicate-check",
          body_dup, rdup,
          {"http_ok": ok(rdup), "score_1": abs(score - 1.0) < 1e-6,
           "existing_count_ge_1": int(ddup.get("existingCount") or 0) >= 1},
          "HTTP 200 + code 200; duplicateScore=1.0; existingCount>=1")
    kx = "d8w4-%s-qx" % sfx
    body_x = {"questionId": qid, "content": "<script>alert(1)</script>", "requestKey": kx}
    rx = api("POST", "/d8/qa/draft", body_x)
    dx = rx.get("data") or {}
    xss_sql = "select id, content from sys_d8_qa_governance where request_key='%s';" % kx
    xss_rows = psql(xss_sql)
    xss_title = str(dx.get("content") or "")
    xss_blocked = (not ok(rx)) and ("XSS" in str(rx.get("msg") or ""))
    xss_sanitized = ok(rx) and ("<script" not in xss_title.lower())
    xss_db_clean = all("<script" not in str(row[1]).lower()
                       for row in xss_rows if len(row) > 1 and row[0] != "_psql_error")
    f.add("xss_payload", "XSS 回答内容被拒绝或净化且不落原文", "POST", "/d8/qa/draft", body_x, rx,
          {"xss_blocked_or_sanitized": xss_blocked or xss_sanitized, "db_no_script": xss_db_clean},
          "拒绝并返回 D8_QA_XSS_BLOCKED，或净化后落库且库中无 <script>",
          db={"label": "xss_row", "sql": xss_sql, "rows": xss_rows})
    body_ad = {"questionId": qid, "answerId": aid, "bountyPoints": 50, "requestKey": "d8w4-%s-q2" % sfx}
    rad = api("POST", "/d8/qa/adopt", body_ad)
    dad = rad.get("data") or {}
    id_ad = dad.get("id")
    f.add("adopt_settle_bounty", "采纳回答并结算悬赏落 SETTLED", "POST", "/d8/qa/adopt", body_ad, rad,
          {"http_ok": ok(rad), "status_settled": dad.get("status") == "SETTLED",
           "bounty_50": int(dad.get("bountyPoints") or 0) == 50},
          "HTTP 200 + code 200; status=SETTLED; bountyPoints=50")
    body_ad2 = {"questionId": qid, "answerId": aid, "bountyPoints": 10, "requestKey": "d8w4-%s-q3" % sfx}
    rad2 = api("POST", "/d8/qa/adopt", body_ad2)
    f.add("second_bounty_rejected", "同一问题悬赏二次结算被拒绝", "POST", "/d8/qa/adopt", body_ad2, rad2,
          {"rejected": not ok(rad2), "error_code": err_is(rad2, "D8_QA_BOUNTY_ALREADY_SETTLED")},
          "拒绝并返回 D8_QA_BOUNTY_ALREADY_SETTLED")
    body_bad = {"questionId": qid2, "answerId": aid, "bountyPoints": 10001,
                "requestKey": "d8w4-%s-q4" % sfx}
    rbad = api("POST", "/d8/qa/adopt", body_bad)
    f.add("bounty_range_rejected", "悬赏积分越界被拒绝", "POST", "/d8/qa/adopt", body_bad, rbad,
          {"rejected": not ok(rbad), "error_code": err_is(rbad, "D8_QA_BOUNTY_INVALID")},
          "拒绝并返回 D8_QA_BOUNTY_INVALID")
    q = urllib.parse.urlencode({"questionId": qid})
    r_list = api("GET", "/d8/qa/list?" + q)
    f.add("list_query", "按 questionId 查询命中草稿与结算记录", "GET", "/d8/qa/list?" + q, None, r_list,
          {"http_ok": ok(r_list), "contains_draft": contains_id(r_list.get("data"), id1),
           "contains_adopt": contains_id(r_list.get("data"), id_ad)},
          "HTTP 200 + code 200; data 含草稿与采纳记录")
    r_noauth = api("GET", "/d8/qa/list", token="invalid-token-for-gate-check")
    f.add("unauthenticated_rejected", "无效 token 访问被鉴权门禁拒绝", "GET", "/d8/qa/list", None, r_noauth,
          {"http_401_or_403": r_noauth.get("http") in (401, 403)}, "HTTP 401/403")
    sql_row = ("select id, question_id, answer_id, action, status, bounty_points, ai_generated, ai_label, request_key "
               "from sys_d8_qa_governance where question_id=%s order by id;" % qid)
    rows = psql(sql_row)
    agg_ids = [str(x) for x in (id1, id_ad) if x is not None]
    sql_ev = ("select event_type, aggregate_id, status, correlation_id from sys_event_outbox "
              "where aggregate_type='D8QaGovernance' and aggregate_id in ('%s') order by outbox_id;"
              % "','".join(agg_ids)) if agg_ids else "-- no ids --"
    ev = psql(sql_ev) if agg_ids else []
    ev_types = {r[0] for r in ev if r and not str(r[0]).startswith("_psql")}
    rows_ok = (len(rows) >= 2 and rows[0][0] != "_psql_error"
               and any(r[4] == "DRAFT" and r[6] == "t" and r[7] for r in rows)
               and any(r[4] == "SETTLED" and r[3] == "ADOPT" and r[5] == "50" for r in rows))
    ev_ok = {"D8QaDraftCreated", "D8QaAnswerAdopted", "D8QaBountySettled"}.issubset(ev_types) and all(
        len(r) >= 4 and r[2] == "NEW" and bool(r[3]) for r in ev if r and not str(r[0]).startswith("_psql"))
    f.add("db_readback_and_outbox", "psql 回读治理行与 Outbox 事件", "SQL", sql_row, None,
          {"http": 200, "code": 200, "msg": "psql", "data": {"governanceRows": rows, "outboxEvents": ev},
           "ms": 0},
          {"rows_persisted": rows_ok, "outbox_events_written": ev_ok},
          "治理行含 DRAFT(ai_generated=t)/SETTLED(ADOPT,50)；Outbox 含 DraftCreated/AnswerAdopted/BountySettled",
          db={"label": "governance_and_outbox", "sql": sql_row + " || " + sql_ev,
              "rows": rows + [["--outbox--"]] + ev})
    return f


# ------------------------------------------------------------------ D8-04-01
def run_exam(sfx: str) -> Flow:
    f = Flow("D8-04-01", sfx, "/d8/exam/list")
    base = int(time.time() * 1000) % 900_000_000 + 21
    exam_id = base
    sheet1, sheet2, sheet3 = base + 100, base + 101, base + 102
    k1 = "d8w4-%s-e1" % sfx
    body_g = {"examId": exam_id, "answerSheetId": sheet1, "aiScore": 82.5, "requestKey": k1}
    r1 = api("POST", "/d8/exam/ai-grade", body_g)
    d1 = r1.get("data") or {}
    id1 = d1.get("id")
    f.add("ai_grade_suggestion", "AI 阅卷仅落 AI_GRADED 建议", "POST", "/d8/exam/ai-grade", body_g, r1,
          {"http_ok": ok(r1), "status_ai_graded": d1.get("status") == "AI_GRADED",
           "ai_score_82_5": abs(float(d1.get("aiScore") or 0) - 82.5) < 1e-6},
          "HTTP 200 + code 200; status=AI_GRADED; aiScore=82.5")
    r2 = api("POST", "/d8/exam/ai-grade", body_g)
    d2 = r2.get("data") or {}
    f.add("idempotent_replay", "相同 requestKey 重放返回既有记录", "POST", "/d8/exam/ai-grade", body_g, r2,
          {"http_ok": ok(r2), "same_id": str(d2.get("id")) == str(id1),
           "idempotent_true": d2.get("idempotent") is True},
          "HTTP 200 + code 200; 同一 id; idempotent=true")
    body_rev = {"examId": exam_id, "answerSheetId": sheet1, "humanScore": 85.0, "publish": True,
                "requestKey": "d8w4-%s-e2" % sfx}
    rrev = api("POST", "/d8/exam/review", body_rev)
    drev = rrev.get("data") or {}
    id_rev = drev.get("id")
    f.add("human_review_publish", "人工复核发布成绩并计算分差", "POST", "/d8/exam/review", body_rev, rrev,
          {"http_ok": ok(rrev), "status_published": drev.get("status") == "PUBLISHED",
           "human_score_85": abs(float(drev.get("humanScore") or 0) - 85.0) < 1e-6,
           "score_delta_2_5": abs(float(drev.get("scoreDelta") or 0) - 2.5) < 1e-6},
          "HTTP 200 + code 200; status=PUBLISHED; humanScore=85.0; scoreDelta=2.5")
    body_rev2 = {"examId": exam_id, "answerSheetId": sheet1, "humanScore": 90.0, "publish": True,
                 "requestKey": "d8w4-%s-e3" % sfx}
    rrev2 = api("POST", "/d8/exam/review", body_rev2)
    f.add("second_publish_rejected", "已发布答卷再次发布被拒绝", "POST", "/d8/exam/review", body_rev2, rrev2,
          {"rejected": not ok(rrev2), "error_code": err_is(rrev2, "D8_EXAM_SCORE_ALREADY_PUBLISHED")},
          "拒绝并返回 D8_EXAM_SCORE_ALREADY_PUBLISHED")
    body_oob = {"examId": exam_id, "answerSheetId": sheet1, "aiScore": 120, "requestKey": "d8w4-%s-e4" % sfx}
    roob = api("POST", "/d8/exam/ai-grade", body_oob)
    f.add("score_out_of_range_rejected", "越界分数 120 被拒绝", "POST", "/d8/exam/ai-grade", body_oob, roob,
          {"rejected": not ok(roob), "error_code": err_is(roob, "D8_EXAM_SCORE_INVALID")},
          "拒绝并返回 D8_EXAM_SCORE_INVALID")
    body_g2 = {"examId": exam_id, "answerSheetId": sheet2, "aiScore": 70.0, "requestKey": "d8w4-%s-e5" % sfx}
    rg2 = api("POST", "/d8/exam/ai-grade", body_g2)
    body_flag = {"examId": exam_id, "answerSheetId": sheet2, "reason": "D8W4 防作弊标记 %s" % sfx,
                 "requestKey": "d8w4-%s-e6" % sfx}
    rflag = api("POST", "/d8/exam/cheat-flag", body_flag)
    dflag = rflag.get("data") or {}
    id_flag = dflag.get("id")
    f.add("cheat_flag", "防作弊标记落 FLAGGED", "POST", "/d8/exam/cheat-flag", body_flag, rflag,
          {"http_ok": ok(rflag), "status_flagged": dflag.get("status") == "FLAGGED",
           "anti_cheat_true": dflag.get("antiCheatFlag") is True},
          "HTTP 200 + code 200; status=FLAGGED; antiCheatFlag=true")
    body_revf = {"examId": exam_id, "answerSheetId": sheet2, "humanScore": 75.0, "publish": True,
                 "requestKey": "d8w4-%s-e7" % sfx}
    rrevf = api("POST", "/d8/exam/review", body_revf)
    f.add("flagged_sheet_review_rejected", "作弊冻结答卷的成绩复核被拒绝", "POST", "/d8/exam/review",
          body_revf, rrevf,
          {"rejected": not ok(rrevf), "error_code": err_is(rrevf, "D8_EXAM_SHEET_FLAGGED")},
          "拒绝并返回 D8_EXAM_SHEET_FLAGGED")
    body_rev3 = {"examId": exam_id, "answerSheetId": sheet3, "humanScore": 80.0, "publish": True,
                 "requestKey": "d8w4-%s-e8" % sfx}
    rrev3 = api("POST", "/d8/exam/review", body_rev3)
    f.add("review_without_ai_rejected", "缺少 AI 初评直接人工复核被拒绝", "POST", "/d8/exam/review",
          body_rev3, rrev3,
          {"rejected": not ok(rrev3), "error_code": err_is(rrev3, "D8_EXAM_HUMAN_REVIEW_REQUIRED")},
          "拒绝并返回 D8_EXAM_HUMAN_REVIEW_REQUIRED")
    q = urllib.parse.urlencode({"examId": exam_id})
    r_list = api("GET", "/d8/exam/list?" + q)
    f.add("list_query", "按 examId 查询命中发布与防作弊记录", "GET", "/d8/exam/list?" + q, None, r_list,
          {"http_ok": ok(r_list), "contains_published": contains_id(r_list.get("data"), id_rev),
           "contains_flagged": contains_id(r_list.get("data"), id_flag)},
          "HTTP 200 + code 200; data 含 PUBLISHED 与 FLAGGED 记录")
    r_noauth = api("GET", "/d8/exam/list", token="invalid-token-for-gate-check")
    f.add("unauthenticated_rejected", "无效 token 访问被鉴权门禁拒绝", "GET", "/d8/exam/list", None, r_noauth,
          {"http_401_or_403": r_noauth.get("http") in (401, 403)}, "HTTP 401/403")
    sql_row = ("select id, exam_id, answer_sheet_id, action, status, ai_score, human_score, score_delta, "
               "anti_cheat_flag, request_key from sys_d8_exam_governance where exam_id=%s order by id;"
               % exam_id)
    rows = psql(sql_row)
    agg_ids = [str(x) for x in (id1, id_rev, id_flag) if x is not None]
    sql_ev = ("select event_type, aggregate_id, status, correlation_id from sys_event_outbox "
              "where aggregate_type='D8ExamGovernance' and aggregate_id in ('%s') order by outbox_id;"
              % "','".join(agg_ids)) if agg_ids else "-- no ids --"
    ev = psql(sql_ev) if agg_ids else []
    ev_types = {r[0] for r in ev if r and not str(r[0]).startswith("_psql")}
    rows_ok = (len(rows) >= 3 and rows[0][0] != "_psql_error"
               and any(r[4] == "AI_GRADED" and str(r[5]).startswith("82.50") for r in rows)
               and any(r[4] == "PUBLISHED" and str(r[6]).startswith("85.00") and str(r[7]).startswith("2.50")
                       for r in rows)
               and any(r[4] == "FLAGGED" and r[8] == "t" for r in rows))
    ev_ok = {"D8ExamAiGraded", "D8ExamScorePublished", "D8ExamAntiCheatFlagged"}.issubset(ev_types) and all(
        len(r) >= 4 and r[2] == "NEW" and bool(r[3]) for r in ev if r and not str(r[0]).startswith("_psql"))
    f.add("db_readback_and_outbox", "psql 回读治理行与 Outbox 事件", "SQL", sql_row, None,
          {"http": 200, "code": 200, "msg": "psql", "data": {"governanceRows": rows, "outboxEvents": ev},
           "ms": 0},
          {"rows_persisted": rows_ok, "outbox_events_written": ev_ok},
          "治理行含 AI_GRADED(82.50)/PUBLISHED(85.00, delta 2.50)/FLAGGED(anti_cheat_flag=t)；Outbox 含三类事件",
          db={"label": "governance_and_outbox", "sql": sql_row + " || " + sql_ev,
              "rows": rows + [["--outbox--"]] + ev})
    return f


# ------------------------------------------------------------------ D8-05-01
def run_knowledge(sfx: str) -> Flow:
    f = Flow("D8-05-01", sfx, "/d8/knowledge/list")
    source_id = "d8w4-src-%s" % sfx
    k1 = "d8w4-%s-k1" % sfx
    body_d = {"knowledgeType": "NOTE", "sourceId": source_id, "title": "D8W4 笔记草稿 %s" % sfx,
              "aiSummary": "AI 摘要草稿", "requestKey": k1}
    r1 = api("POST", "/d8/knowledge/draft", body_d)
    d1 = r1.get("data") or {}
    id1 = d1.get("id")
    f.add("draft_private", "知识摘要草稿默认 DRAFT + PRIVATE", "POST", "/d8/knowledge/draft", body_d, r1,
          {"http_ok": ok(r1), "status_draft": d1.get("status") == "DRAFT",
           "visibility_private": d1.get("visibility") == "PRIVATE"},
          "HTTP 200 + code 200; status=DRAFT; visibility=PRIVATE")
    r2 = api("POST", "/d8/knowledge/draft", body_d)
    d2 = r2.get("data") or {}
    f.add("idempotent_replay", "相同 requestKey 重放返回既有记录", "POST", "/d8/knowledge/draft", body_d, r2,
          {"http_ok": ok(r2), "same_id": str(d2.get("id")) == str(id1),
           "idempotent_true": d2.get("idempotent") is True},
          "HTTP 200 + code 200; 同一 id; idempotent=true")
    body_bad = {"knowledgeType": "NOTE", "sourceId": source_id, "sourceVersion": "1.0",
                "visibility": "PRIVATE", "sourceTrace": "trace-without-source-and-version",
                "requestKey": "d8w4-%s-k2" % sfx}
    rbad = api("POST", "/d8/knowledge/register", body_bad)
    f.add("trace_required_rejected", "来源追踪缺少来源/版本被拒绝", "POST", "/d8/knowledge/register",
          body_bad, rbad,
          {"rejected": not ok(rbad), "error_code": err_is(rbad, "D8_KNOWLEDGE_TRACE_REQUIRED")},
          "拒绝并返回 D8_KNOWLEDGE_TRACE_REQUIRED")
    body_reg = {"knowledgeType": "NOTE", "sourceId": source_id, "sourceVersion": "1.0",
                "visibility": "TENANT",
                "sourceTrace": "source=%s version=1.0 (D8W4 live E2E)" % source_id,
                "requestKey": "d8w4-%s-k3" % sfx}
    rreg = api("POST", "/d8/knowledge/register", body_reg)
    dreg = rreg.get("data") or {}
    id2 = dreg.get("id")
    f.add("register_active", "来源可追溯的知识登记落 ACTIVE", "POST", "/d8/knowledge/register", body_reg, rreg,
          {"http_ok": ok(rreg), "status_active": dreg.get("status") == "ACTIVE",
           "source_version_1_0": dreg.get("sourceVersion") == "1.0",
           "source_trace_contains": source_id in str(dreg.get("sourceTrace") or "")},
          "HTTP 200 + code 200; status=ACTIVE; sourceVersion=1.0; sourceTrace 含 sourceId")
    q = urllib.parse.urlencode({"keyword": source_id})
    r_list = api("GET", "/d8/knowledge/list?" + q)
    f.add("list_query_keyword", "按来源关键字检索命中草稿与登记记录", "GET", "/d8/knowledge/list?" + q, None,
          r_list,
          {"http_ok": ok(r_list), "contains_draft": contains_id(r_list.get("data"), id1),
           "contains_active": contains_id(r_list.get("data"), id2)},
          "HTTP 200 + code 200; data 含草稿与登记记录")
    body_exp = {"reason": "D8W4 过期演练 %s" % sfx, "requestKey": "d8w4-%s-k4" % sfx}
    rexp = api("POST", "/d8/knowledge/%s/expire" % id2, body_exp)
    dexp = rexp.get("data") or {}
    f.add("expire_active", "生效知识标记过期落 EXPIRED", "POST", "/d8/knowledge/%s/expire" % id2,
          body_exp, rexp,
          {"http_ok": ok(rexp), "status_expired": dexp.get("status") == "EXPIRED"},
          "HTTP 200 + code 200; status=EXPIRED")
    body_exp2 = {"reason": "重复过期", "requestKey": "d8w4-%s-k5" % sfx}
    rexp2 = api("POST", "/d8/knowledge/%s/expire" % id2, body_exp2)
    f.add("expire_twice_rejected", "已过期知识再次过期被状态守卫拒绝", "POST",
          "/d8/knowledge/%s/expire" % id2, body_exp2, rexp2,
          {"rejected": not ok(rexp2), "error_code": err_is(rexp2, "D8_KNOWLEDGE_STATE_INVALID")},
          "拒绝并返回 D8_KNOWLEDGE_STATE_INVALID")
    body_expd = {"reason": "草稿不可过期", "requestKey": "d8w4-%s-k6" % sfx}
    rexpd = api("POST", "/d8/knowledge/%s/expire" % id1, body_expd)
    f.add("expire_draft_rejected", "DRAFT 草稿不可标记过期", "POST", "/d8/knowledge/%s/expire" % id1,
          body_expd, rexpd,
          {"rejected": not ok(rexpd), "error_code": err_is(rexpd, "D8_KNOWLEDGE_STATE_INVALID")},
          "拒绝并返回 D8_KNOWLEDGE_STATE_INVALID")
    kx = "d8w4-%s-kx" % sfx
    body_x = {"knowledgeType": "POLICY", "sourceId": source_id,
              "title": "XSS probe <script>alert(1)</script>", "aiSummary": "<script>alert(1)</script>",
              "requestKey": kx}
    rx = api("POST", "/d8/knowledge/draft", body_x)
    dx = rx.get("data") or {}
    xss_sql = "select id, title, ai_summary from sys_d8_knowledge_governance where request_key='%s';" % kx
    xss_rows = psql(xss_sql)
    xss_text = (str(dx.get("title") or "") + str(dx.get("sourceTrace") or ""))
    xss_blocked = (not ok(rx)) and ("XSS" in str(rx.get("msg") or ""))
    xss_sanitized = ok(rx) and ("<script" not in xss_text.lower())
    xss_db_clean = all("<script" not in (str(row[1]) + str(row[2] if len(row) > 2 else "")).lower()
                       for row in xss_rows if len(row) > 1 and row[0] != "_psql_error")
    f.add("xss_payload", "XSS 摘要/标题被拒绝或净化且不落原文", "POST", "/d8/knowledge/draft", body_x, rx,
          {"xss_blocked_or_sanitized": xss_blocked or xss_sanitized, "db_no_script": xss_db_clean},
          "拒绝并返回 D8_KNOWLEDGE_XSS_BLOCKED，或净化后落库且库中无 <script>",
          db={"label": "xss_row", "sql": xss_sql, "rows": xss_rows})
    r_noauth = api("GET", "/d8/knowledge/list", token="invalid-token-for-gate-check")
    f.add("unauthenticated_rejected", "无效 token 访问被鉴权门禁拒绝", "GET", "/d8/knowledge/list", None,
          r_noauth, {"http_401_or_403": r_noauth.get("http") in (401, 403)}, "HTTP 401/403")
    sql_row = ("select id, knowledge_type, source_id, source_version, visibility, status, owner_id, request_key "
               "from sys_d8_knowledge_governance where source_id='%s' order by id;" % source_id)
    rows = psql(sql_row)
    agg_ids = [str(x) for x in (id1, id2) if x is not None]
    sql_ev = ("select event_type, aggregate_id, status, correlation_id from sys_event_outbox "
              "where aggregate_type='D8KnowledgeAsset' and aggregate_id in ('%s') order by outbox_id;"
              % "','".join(agg_ids)) if agg_ids else "-- no ids --"
    ev = psql(sql_ev) if agg_ids else []
    ev_types = {r[0] for r in ev if r and not str(r[0]).startswith("_psql")}
    rows_ok = (len(rows) >= 2 and rows[0][0] != "_psql_error"
               and any(r[1] == "NOTE" and r[4] == "PRIVATE" and r[5] == "DRAFT" for r in rows)
               and any(r[1] == "NOTE" and r[3] == "1.0" and r[4] == "TENANT" and r[5] == "EXPIRED" for r in rows))
    ev_ok = {"D8KnowledgeDrafted", "D8KnowledgeRegistered", "D8KnowledgeExpired"}.issubset(ev_types) and all(
        len(r) >= 4 and r[2] == "NEW" and bool(r[3]) for r in ev if r and not str(r[0]).startswith("_psql"))
    f.add("db_readback_and_outbox", "psql 回读治理行与 Outbox 事件", "SQL", sql_row, None,
          {"http": 200, "code": 200, "msg": "psql", "data": {"governanceRows": rows, "outboxEvents": ev},
           "ms": 0},
          {"rows_persisted": rows_ok, "outbox_events_written": ev_ok},
          "治理行含 DRAFT(PRIVATE) 与 EXPIRED(TENANT, v1.0)；Outbox 含 Drafted/Registered/Expired",
          db={"label": "governance_and_outbox", "sql": sql_row + " || " + sql_ev,
              "rows": rows + [["--outbox--"]] + ev})
    return f


RUNNERS = {
    "D8-01-01": run_content,
    "D8-02-01": run_community,
    "D8-03-01": run_qa,
    "D8-04-01": run_exam,
    "D8-05-01": run_knowledge,
}


# ------------------------------------------------------------------ EVAL
def build_eval(flow: Flow, e2e: dict, golden: dict) -> dict:
    cases = []
    for i, s in enumerate(flow.steps, 1):
        cases.append({
            "id": "%s-L%02d" % (flow.task, i),
            "step": s["step"],
            "description": s["description"],
            "request": s["request"],
            "expected": s["expected"],
            "actual": {
                "http": s["response"].get("http"),
                "code": s["response"].get("code"),
                "msg": s["response"].get("msg"),
                "data": s["response"].get("data"),
                "ms": s["response"].get("ms"),
            },
            "dbObservation": s.get("dbObservation"),
            "assertions": s["assertions"],
            "passed": s["passed"],
        })
    live_total = len(cases)
    live_passed = sum(1 for c in cases if c["passed"])
    assert_total = sum(len(c["assertions"]) for c in cases)
    assert_passed = sum(1 for c in cases for v in c["assertions"].values() if v)
    live_ok = live_total > 0 and live_passed == live_total
    golden_ok = golden.get("status") == "passed"
    status = "passed" if (live_ok and golden_ok) else "failed"
    live_metrics = {
        "total": live_total,
        "passed": live_passed,
        "failed": live_total - live_passed,
        "passRate": round(live_passed / live_total, 6) if live_total else 0.0,
        "assertionTotal": assert_total,
        "assertionPassed": assert_passed,
    }
    golden_info = {
        "suite": golden.get("suite"),
        "method": "executed deterministic Action Mesh reference router over Golden Set cases",
        "status": golden.get("status"),
        "metrics": golden.get("metrics"),
        "categories": golden.get("categories"),
        "thresholds": golden.get("thresholds"),
        "failures": golden.get("failures"),
        "contractErrors": golden.get("contractErrorSamples"),
    }
    return {
        "task": flow.task,
        "check": "E-EVAL",
        "status": status,
        "method": ("live HTTP response evaluation: %d deterministic cases (request -> expected -> actual HTTP + "
                   "PostgreSQL readback) executed against %s with real JWT; plus %d-case Action Mesh Golden Set "
                   "routing suite executed in-process" %
                   (live_total, BASE, (golden.get("metrics") or {}).get("total") or 0)),
        "scope": "live HTTP responses and PostgreSQL readback on running 8083 service (live action/response evaluation)",
        "evaluatedAt": now(),
        "endpoint": flow.endpoint,
        "suite": golden.get("suite"),
        "metrics": dict(live_metrics, passRate=round(live_passed / live_total, 6) if live_total else 0.0),
        "liveEvaluation": {
            "base": BASE,
            "database": "postgresql://%s:%s/%s" % (DB["host"], DB["port"], DB["dbname"]),
            "cases": cases,
            "metrics": live_metrics,
        },
        "goldenSet": golden_info,
        "e2eSummary": e2e.get("summary"),
        "failures": [c["id"] + ":" + c["step"] for c in cases if not c["passed"]],
    }


def eval_markdown(ev: dict) -> str:
    m = ev["metrics"]
    g = ev["goldenSet"]
    gm = g.get("metrics") or {}
    lines = [
        "# %s E-EVAL Report" % ev["task"],
        "",
        "- Status: **%s**" % ev["status"],
        "- Method: %s" % ev["method"],
        "- Scope: %s" % ev["scope"],
        "- Endpoint: `%s`" % ev["endpoint"],
        "- Evaluated at: %s" % ev["evaluatedAt"],
        "",
        "## Live HTTP response evaluation",
        "",
        "| Metric | Value |",
        "|---|---:|",
        "| Cases executed | %d |" % m["total"],
        "| Cases passed | %d |" % m["passed"],
        "| Case pass rate | %.2f%% |" % (m["passRate"] * 100),
        "| Assertions passed | %d / %d |" % (m["assertionPassed"], m["assertionTotal"]),
        "",
        "| # | Step | HTTP | code | Passed |",
        "|---:|---|---:|---:|---|",
    ]
    for i, c in enumerate(ev["liveEvaluation"]["cases"], 1):
        a = c["actual"]
        lines.append("| %d | %s | %s | %s | %s |" %
                     (i, c["step"], a.get("http"), a.get("code"), "yes" if c["passed"] else "NO"))
    lines.extend([
        "",
        "## Golden Set routing suite (executed in-process)",
        "",
        "- Suite: %s v%s" % ((g.get("suite") or {}).get("name"), (g.get("suite") or {}).get("version")),
        "- Status: %s" % g.get("status"),
        "- Cases: %s total / %s passed / %s failed" % (gm.get("total"), gm.get("passed"), gm.get("failed")),
        "- Pass rate: %.2f%%" % ((gm.get("passRate") or 0) * 100),
        "- Unauthorized actions: %s" % gm.get("unauthorizedActions"),
        "- HitL accuracy: %.2f%%" % ((gm.get("hitlAccuracy") or 0) * 100),
        "- Contract errors: %s" % gm.get("contractErrors"),
        "",
    ])
    return "\n".join(lines)


# ------------------------------------------------------------------ PARITY
def load_json(path: Path):
    import io
    with io.open(str(path), "r", encoding="utf-8-sig") as f:
        return json.load(f)


def build_parity(task: str, suite_name: str, endpoint: str) -> dict:
    ui_path = ROOT / "spec" / "ui" / ("%s.json" % suite_name)
    ui = load_json(ui_path)
    actions = {}
    for p in sorted((ROOT / "spec" / "actions").glob("*.json")):
        d = load_json(p)
        if isinstance(d, dict) and d.get("action"):
            actions[d["action"]] = d
    route_files = [WEB_ROOT / "src/router/elegant/routes.ts", WEB_ROOT / "src/router/routes/index.ts"]
    existing_route_files = [str(p) for p in route_files if p.exists()]
    routes_text = "\n".join(p.read_text(encoding="utf-8", errors="replace") for p in route_files if p.exists())
    classic = (ui.get("fallback") or {}).get("classicRoute", "")
    classic_ok = bool(classic) and (("path: '%s'" % classic) in routes_text
                                    or ('path: "%s"' % classic) in routes_text)
    binding_actions = {k: v for k, v in (ui.get("bindings") or {}).items() if k != "fallback"}
    comp_actions = []
    columns = []
    for comp in ui.get("components", []):
        comp_actions.extend(comp.get("actions") or [])
        if comp.get("type") == "Table":
            columns.extend(comp.get("columns") or [])
    referenced = sorted(set(list(binding_actions.values()) + comp_actions
                             + ([c.get("source") for c in ui.get("components", []) if c.get("source")] or [])))
    missing_actions = [a for a in referenced if a not in actions]
    parity_yaml = ROOT / "ui-parity" / "d8" / suite_name / ("%s.yaml" % suite_name)
    parity_cases = 0
    if parity_yaml.exists():
        for line in parity_yaml.read_text(encoding="utf-8").splitlines():
            if line.strip().startswith("- id:"):
                parity_cases += 1
    live = api("GET", endpoint)
    records = live.get("data") if isinstance(live.get("data"), list) else []
    observed_keys = sorted(records[0].keys()) if records else []
    missing_columns = [c for c in columns if c not in observed_keys] if records else list(columns)
    camel_case_ok = all(c[:1].islower() and ("_" not in c) for c in columns)
    checks = {
        "classic_route_in_frontend_routes": classic_ok,
        "ui_schema_id_matches": ui.get("uiSchemaId") == suite_name,
        "ui_schema_fallback_binding_matches": (ui.get("bindings") or {}).get("fallback") == classic,
        "ui_schema_actions_registered": not missing_actions,
        "parity_suite_cases_ge_3": parity_cases >= 3,
        "live_list_http_ok": ok(live),
        "live_list_has_records": bool(records),
        "ui_schema_columns_present_in_live_response": bool(records) and not missing_columns,
        "ui_schema_columns_camel_case": camel_case_ok,
    }
    passed = all(checks.values())
    return {
        "task": task,
        "check": "E-PARITY",
        "classicRoute": classic,
        "sharedPort": None,
        "parityCases": parity_cases,
        "uiSchema": "spec/ui/%s.json" % suite_name,
        "paritySuite": "ui-parity/d8/%s/%s.yaml" % (suite_name, suite_name),
        "liveVerification": {
            "checkedAt": now(),
            "listEndpoint": endpoint,
            "http": live.get("http"),
            "code": live.get("code"),
            "recordCount": len(records),
            "observedResponseKeys": observed_keys,
            "uiSchemaColumns": columns,
            "missingColumns": missing_columns,
            "classicRoute": classic,
            "frontendRouteFiles": existing_route_files,
            "uiSchemaActions": referenced,
            "missingActions": missing_actions,
            "acronym": {
                "checked": True,
                "meaning": "UI Schema 列名（camelCase 字段名/缩写）与真实 list 响应 JSON 键一致",
                "columns": columns,
                "observedKeys": observed_keys,
                "missing": missing_columns,
                "camelCase": camel_case_ok,
            },
        },
        "checks": checks,
        "errors": [k for k, v in checks.items() if not v],
        "status": "passed" if passed else "failed",
        "verifiedAt": now(),
    }


# ------------------------------------------------------------------ main
def update_summary(task: str, e2e: dict, ev: dict, parity: dict, sfx: str) -> bool:
    all_ok = (e2e["status"] == "passed" and ev["status"] == "passed" and parity["status"] == "passed")
    sp = EVIDENCE / task / "summary.json"
    if not sp.exists():
        return False
    s = load_json(sp)
    s["evidenceSummary"] = s.get("evidenceSummary") or {}
    s["evidenceSummary"].update({"e_e2e": e2e["status"], "e_eval": ev["status"],
                                 "e_parity": parity["status"]})
    if all_ok:
        ts = now()
        ep = TASKS[task]["endpoint"]
        live_n = ev["metrics"]["total"]
        s["evidenceGrade"] = "E-A"
        s["method"] = ("真实运行产物：scripts/ai-native/live_d8_w4_upgrade.py 于 %s 对 8083 在线服务执行 %s 业务流 "
                       "真实 HTTP E2E（含正向/拒绝/无效 token 鉴权路径 %d 步，全部断言通过）+ psql 回读治理表与 "
                       "sys_event_outbox；EVAL 为真实 HTTP 响应与 DB 回读的确定性评测 %d 例 + 真实执行 60 例 "
                       "Action Mesh Golden Set 路由；PARITY 以真实 list 响应字段核对 classicRoute/uiSchema；端点 %s"
                       % (ts, task, len(e2e["steps"]), live_n, ep))
        s["evidenceConfidence"] = "high"
        s["gradedAt"] = ts[:10]
        s["gradedBy"] = "真实运行复核（2026-12-25，live_d8_w4_upgrade.py）：E2E/EVAL/PARITY 真实执行，解除 E-B"
        s["liveRun"] = {
            "verifiedAt": ts,
            "endpoint": ep,
            "script": "scripts/ai-native/live_d8_w4_upgrade.py",
            "artifacts": ["e_e2e.json", "e_eval.json", "e_eval_report.md", "e_parity.json"],
            "suffix": sfx,
            "dims": {"E2E": e2e["status"], "EVAL": ev["status"], "PARITY": parity["status"]},
            "assertions": {"e2e": "%d/%d" % (e2e["passedAssertions"], e2e["totalAssertions"]),
                           "eval": "%d/%d" % (ev["metrics"]["passed"], ev["metrics"]["total"])},
        }
        s["regradeResolution"] = (
            "2026-12-25 解除 E-B：live_d8_w4_upgrade.py 对 8083 真实执行 %d 步业务流 HTTP 请求并 psql 回读落库/Outbox，"
            "e_e2e.json 为真实 HTTP+DB 产物（httpE2e=true, dbE2e=true）；e_eval.json 为真实响应确定性评测 %d 例 + "
            "60 例 Golden Set 真实执行；e_parity.json 以真实 list 响应字段核对。原 overclaim 指出的 Mockito 方法名/"
            "离线字面量问题已由真实运行产物替换。" % (len(e2e["steps"]), live_n))
        s.pop("overclaim", None)
        s.pop("notVerified", None)
    else:
        s["liveRun"] = {
            "verifiedAt": now(),
            "endpoint": TASKS[task]["endpoint"],
            "script": "scripts/ai-native/live_d8_w4_upgrade.py",
            "dims": {"E2E": e2e["status"], "EVAL": ev["status"], "PARITY": parity["status"]},
            "failedAssertions": e2e.get("failedAssertions"),
        }
    dump(sp, s)
    return all_ok


def main() -> int:
    global TOKEN
    ap = argparse.ArgumentParser(description="D8 五卡真实运行证据升级")
    ap.add_argument("--task", action="append", default=[], help="只跑指定任务（可重复）")
    args = ap.parse_args()
    which = args.task or list(RUNNERS)
    TOKEN = login()
    # 真实执行 60 例 Golden Set 路由（eval_d8.evaluate_suite 会先写 e_eval.json，随后被合并结果覆盖）
    sys.path.insert(0, str(Path(__file__).resolve().parent))
    import eval_d8  # noqa: E402
    actions, permissions, events = eval_d8._contract_index(ROOT)
    rc = 0
    for task in which:
        cfg = TASKS[task]
        sfx = "w4-%s-%s" % (datetime.datetime.now().strftime("%Y%m%d%H%M%S"), task.split("-")[1])
        flow = RUNNERS[task](sfx)
        e2e = flow.e2e_payload()
        golden = eval_d8.evaluate_suite(ROOT, cfg["suite"], actions, permissions, events)
        ev = build_eval(flow, e2e, golden)
        parity = build_parity(task, cfg["suite"], cfg["endpoint"])
        out = EVIDENCE / task
        dump(out / "e_e2e.json", e2e)
        dump(out / "e_eval.json", ev)
        (out / "e_eval_report.md").write_text(eval_markdown(ev), encoding="utf-8")
        dump(out / "e_parity.json", parity)
        upgraded = update_summary(task, e2e, ev, parity, sfx)
        status = "PASS" if upgraded else "CHECK"
        print("[d8-live-upgrade] %s %s e2e=%s(%d/%d) eval=%s(%d/%d) parity=%s" % (
            task, status, e2e["status"], e2e["passedAssertions"], e2e["totalAssertions"],
            ev["status"], ev["metrics"]["passed"], ev["metrics"]["total"], parity["status"]), flush=True)
        if e2e.get("failedAssertions"):
            print("  e2e failed: %s" % e2e["failedAssertions"], flush=True)
        if parity.get("errors"):
            print("  parity failed: %s" % parity["errors"], flush=True)
        if ev.get("failures"):
            print("  eval failed: %s" % ev["failures"], flush=True)
        if not upgraded:
            rc = 2
    return rc


if __name__ == "__main__":
    raise SystemExit(main())
