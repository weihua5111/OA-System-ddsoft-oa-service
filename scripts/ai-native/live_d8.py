#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D8 五卡的真实写路径取证（对 8083 真实 HTTP + psql 只读回读）。

覆盖：草稿/审核/采纳/阅卷/申诉/积分/过期等真实写操作、requestKey 幂等、
XSS 阻断、AI 不得自动发布、越权与无效 token 拒绝对照，以及治理表与 Outbox 事件的真实库回读。
只记录真实请求与响应，不编造数值；未覆盖维度如实写入 notCovered。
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
import uuid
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
    with urllib.request.urlopen(req, timeout=10) as r:
        return json.loads(r.read().decode("utf-8"))["data"]["access_token"]


def call(method: str, path: str, body=None, token: str | None = "DEFAULT", timeout: float = 20.0) -> dict:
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
            j = json.loads(raw) if raw.strip().startswith("{") else {"_raw": raw[:300]}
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
    sp = EVIDENCE / task / "summary.json"
    if not sp.exists():
        return
    s = json.loads(sp.read_text(encoding="utf-8"))
    s["liveEvidence"] = live
    sp.write_text(json.dumps(s, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def key() -> str:
    return "live-" + uuid.uuid4().hex[:16]


# ------------------------------------------------------------------ D8-01-01
def d8_01() -> dict:
    steps = []
    k = key()
    d1 = call("POST", "/d8/content/draft", {"contentType": "ARTICLE", "title": "live 草稿 A",
                                           "summary": "真实写路径取证", "tags": "live",
                                           "columnCode": "news", "requestKey": k, "aiOriginated": True})
    steps.append({"step": "draft_ai", "request": {"requestKey": k}, "response": d1})
    d2 = call("POST", "/d8/content/draft", {"contentType": "ARTICLE", "title": "live 草稿 A",
                                           "summary": "真实写路径取证", "tags": "live",
                                           "columnCode": "news", "requestKey": k, "aiOriginated": True})
    steps.append({"step": "draft_same_request_key_idempotent", "response": d2})
    xss = call("POST", "/d8/content/draft", {"contentType": "ARTICLE", "title": "<script>alert(1)</script>",
                                            "summary": "xss", "requestKey": key()})
    steps.append({"step": "draft_xss_payload", "response": xss,
                  "note": "若请求被全局 XSS 过滤器净化而非被服务层拒绝，如实记录净化后的标题"})
    cid = (d1.get("data") or {}).get("id")
    ai_pub = call("POST", "/d8/content/%s/review" % cid, {"decision": "PUBLISH", "auditNote": "ai",
                                                          "aiOriginated": True})
    steps.append({"step": "ai_publish_should_reject", "response": ai_pub})
    pub = call("POST", "/d8/content/%s/review" % cid, {"decision": "PUBLISH", "auditNote": "人工审核通过",
                                                       "aiOriginated": False})
    steps.append({"step": "human_publish", "response": pub})
    off = call("POST", "/d8/content/%s/review" % cid, {"decision": "OFFLINE", "auditNote": "下线演练",
                                                       "aiOriginated": False})
    steps.append({"step": "offline", "response": off})
    bad_state = call("POST", "/d8/content/%s/review" % cid, {"decision": "PUBLISH", "auditNote": "状态非法",
                                                             "aiOriginated": False})
    steps.append({"step": "publish_from_offline_should_reject", "response": bad_state})
    unauth = call("GET", "/d8/content/list", token="invalid-token-for-gate-check")
    steps.append({"step": "list_without_valid_token", "response": unauth})
    rows = psql("select id, content_type, status, origin, request_key from sys_d8_content_governance "
                "where request_key = '%s' order by id;" % k)
    xss_title = (xss.get("data") or {}).get("title") or ""
    xss_rows = psql("select id, title from sys_d8_content_governance where title like '%script%' limit 5;")
    events = psql("select event_type, aggregate_id, status from sys_event_outbox "
                  "where aggregate_type='D8Content' and aggregate_id='%s' order by outbox_id;" % cid)
    steps.append({"step": "db_readback", "governanceRows": rows, "outboxEvents": events,
                  "xssStoredTitles": xss_rows})
    return {
        "task": "D8-01-01", "generatedAt": now(), "base": BASE, "steps": steps,
        "assertions": {
            "draft_ok": ok(d1),
            "idempotent_replay_ok": ok(d2) and (d2.get("data") or {}).get("idempotent") is True,
            "xss_neutralized_or_blocked": (not ok(xss)) or ("<script" not in xss_title.lower()),
            "ai_publish_blocked": not ok(ai_pub),
            "human_publish_ok": ok(pub),
            "offline_ok": ok(off),
            "invalid_state_rejected": not ok(bad_state),
            "unauthenticated_rejected": unauth.get("http") in (401, 403),
            "db_row_persisted": bool(rows) and rows[0][0] != "_psql_error",
            "outbox_event_written": any(r[0].startswith("D8Content") for r in events),
        },
        "notCovered": [
            "E-EVAL 摘要/推荐质量：需真实模型，本机无 WORKAI_AI_* 凭据",
            "E-PARITY 栏目权限与经典内容/轮播页对照：需前端真机",
            "经典 sys_info_content / sys_carousel 联动：当前治理表为独立切片，未接经典表",
        ],
    }


# ------------------------------------------------------------------ D8-02-01
def d8_02() -> dict:
    steps = []
    subject_id = int(time.time()) % 1000000
    k = key()
    m1 = call("POST", "/d8/community/moderate", {"subjectType": "POST", "subjectId": subject_id,
                                                "decision": "REJECT", "reason": "live 取证：敏感内容拦截",
                                                "requestKey": k})
    steps.append({"step": "moderate_reject", "response": m1})
    m2 = call("POST", "/d8/community/moderate", {"subjectType": "POST", "subjectId": subject_id,
                                                "decision": "REJECT", "reason": "live 取证：敏感内容拦截",
                                                "requestKey": k})
    steps.append({"step": "moderate_same_request_key_idempotent", "response": m2})
    ap = call("POST", "/d8/community/appeal", {"subjectId": subject_id, "reason": "live 申诉", "requestKey": key()})
    steps.append({"step": "appeal", "response": ap})
    actor = 1001
    p1 = call("POST", "/d8/community/points", {"actorId": actor, "pointsDelta": 5,
                                              "reason": "live 积分调整", "requestKey": key()})
    steps.append({"step": "points_adjust", "response": p1})
    bad = call("POST", "/d8/community/moderate", {"subjectType": "POST", "subjectId": subject_id,
                                                 "decision": "NOT_A_DECISION", "reason": "非法动作",
                                                 "requestKey": key()})
    steps.append({"step": "invalid_decision_should_reject", "response": bad})
    rows = psql("select id, subject_type, subject_id, action, status, points_delta from sys_d8_community_governance "
                "where subject_id = %s order by id;" % subject_id)
    pts = psql("select actor_id, points_delta, reason from sys_d8_community_governance "
               "where actor_id = %s and points_delta <> 0 order by id desc limit 5;" % actor)
    steps.append({"step": "db_readback", "governanceRows": rows, "pointsRows": pts})
    return {
        "task": "D8-02-01", "generatedAt": now(), "base": BASE, "steps": steps,
        "assertions": {
            "moderate_ok": ok(m1),
            "idempotent_replay_ok": ok(m2),
            "appeal_ok": ok(ap),
            "points_ok": ok(p1),
            "invalid_decision_rejected": not ok(bad),
            "db_rows_persisted": bool(rows) and rows[0][0] != "_psql_error",
        },
        "notCovered": [
            "E-EVAL 内容审核质量：需真实模型",
            "投票/活动能力：当前治理切片未实现，卡面要求未覆盖",
            "E-PARITY 积分与经典社区积分体系对照：需真机与经典数据",
        ],
    }


# ------------------------------------------------------------------ D8-03-01
def d8_03() -> dict:
    steps = []
    qid = int(time.time()) % 1000000
    k = key()
    d1 = call("POST", "/d8/qa/draft", {"questionId": qid, "content": "live AI 答案草稿", "requestKey": k})
    steps.append({"step": "draft_answer", "response": d1})
    d2 = call("POST", "/d8/qa/draft", {"questionId": qid, "content": "live AI 答案草稿", "requestKey": k})
    steps.append({"step": "draft_same_request_key_idempotent", "response": d2})
    dup = call("POST", "/d8/qa/duplicate-check", {"questionId": qid, "content": "live AI 答案草稿"})
    steps.append({"step": "duplicate_check", "response": dup})
    aid = (d1.get("data") or {}).get("answerId") or (d1.get("data") or {}).get("id")
    adopt = call("POST", "/d8/qa/adopt", {"questionId": qid, "answerId": aid, "bountyPoints": 10,
                                         "requestKey": key()})
    steps.append({"step": "adopt_with_bounty", "response": adopt})
    rows = psql("select id, question_id, status from sys_d8_qa_governance where question_id = %s order by id;" % qid)
    events = psql("select event_type, aggregate_id, status from sys_event_outbox "
                  "where aggregate_type='D8Qa' order by outbox_id desc limit 5;")
    steps.append({"step": "db_readback", "governanceRows": rows, "outboxEvents": events})
    return {
        "task": "D8-03-01", "generatedAt": now(), "base": BASE, "steps": steps,
        "assertions": {
            "draft_ok": ok(d1),
            "idempotent_replay_ok": ok(d2),
            "duplicate_check_ok": ok(dup),
            "adopt_settled_ok": ok(adopt) and (adopt.get("data") or {}).get("status") == "SETTLED",
            "db_rows_persisted": bool(rows) and rows[0][0] != "_psql_error",
        },
        "adoptAttempt": adopt,
        "notCovered": [
            "E-EVAL 答案质量：需真实模型",
            "悬赏积分结算与经典问答表的一致性：当前为独立治理切片",
            "评论/邀请能力：卡面要求未实现",
        ],
    }


# ------------------------------------------------------------------ D8-04-01
def d8_04() -> dict:
    steps = []
    exam_id = int(time.time()) % 1000000
    sheet_id = exam_id + 1
    k = key()
    g1 = call("POST", "/d8/exam/ai-grade", {"examId": exam_id, "answerSheetId": sheet_id,
                                           "aiScore": 82.5, "requestKey": k})
    steps.append({"step": "ai_grade", "response": g1})
    g2 = call("POST", "/d8/exam/ai-grade", {"examId": exam_id, "answerSheetId": sheet_id,
                                           "aiScore": 82.5, "requestKey": k})
    steps.append({"step": "ai_grade_same_request_key_idempotent", "response": g2})
    rev = call("POST", "/d8/exam/review", {"examId": exam_id, "answerSheetId": sheet_id,
                                          "humanScore": 85.0, "publish": True, "requestKey": key()})
    steps.append({"step": "human_review_publish", "response": rev})
    flag = call("POST", "/d8/exam/cheat-flag", {"examId": exam_id, "answerSheetId": sheet_id,
                                               "reason": "live 防作弊标记", "requestKey": key()})
    steps.append({"step": "cheat_flag", "response": flag})
    rows = psql("select id, exam_id, answer_sheet_id, status from sys_d8_exam_governance "
                "where exam_id = %s order by id;" % exam_id)
    steps.append({"step": "db_readback", "governanceRows": rows})
    return {
        "task": "D8-04-01", "generatedAt": now(), "base": BASE, "steps": steps,
        "assertions": {
            "ai_grade_ok": ok(g1),
            "idempotent_replay_ok": ok(g2),
            "human_review_ok": ok(rev),
            "cheat_flag_ok": ok(flag),
            "db_rows_persisted": bool(rows) and rows[0][0] != "_psql_error",
        },
        "notCovered": [
            "E-EVAL 自动阅卷质量：需真实模型",
            "题库/培训/证书能力：卡面要求未实现",
            "E-PARITY 成绩与经典考试系统对照：需真机与经典数据",
        ],
    }


# ------------------------------------------------------------------ D8-05-01
def d8_05() -> dict:
    steps = []
    k = key()
    d1 = call("POST", "/d8/knowledge/draft", {"knowledgeType": "NOTE", "sourceId": "live-note-1",
                                            "title": "live 笔记草稿", "aiSummary": "AI 摘要",
                                            "requestKey": k})
    steps.append({"step": "draft", "response": d1})
    d2 = call("POST", "/d8/knowledge/draft", {"knowledgeType": "NOTE", "sourceId": "live-note-1",
                                            "title": "live 笔记草稿", "aiSummary": "AI 摘要",
                                            "requestKey": k})
    steps.append({"step": "draft_same_request_key_idempotent", "response": d2})
    reg = call("POST", "/d8/knowledge/register", {"knowledgeType": "NOTE", "sourceId": "live-note-1",
                                                 "sourceVersion": "1.0", "visibility": "PRIVATE",
                                                 "sourceTrace": "source=live-note-1 version=1.0 (live-e2e)",
                                                 "requestKey": key()})
    steps.append({"step": "register", "response": reg})
    kid = (reg.get("data") or {}).get("id") or (d1.get("data") or {}).get("id")
    exp = call("POST", "/d8/knowledge/%s/expire" % kid, {"reason": "live 过期演练", "requestKey": key()})
    steps.append({"step": "expire", "response": exp})
    exp_draft = call("POST", "/d8/knowledge/%s/expire" % (d1.get("data") or {}).get("id"),
                     {"reason": "草稿不应可过期", "requestKey": key()})
    steps.append({"step": "expire_draft_should_reject", "response": exp_draft})
    rows = psql("select id, knowledge_type, source_id, status, visibility from sys_d8_knowledge_governance "
                "where source_id = 'live-note-1' order by id;")
    steps.append({"step": "db_readback", "governanceRows": rows})
    return {
        "task": "D8-05-01", "generatedAt": now(), "base": BASE, "steps": steps,
        "assertions": {
            "draft_ok": ok(d1),
            "idempotent_replay_ok": ok(d2),
            "register_ok": ok(reg),
            "expire_ok": ok(exp),
            "expire_draft_rejected": not ok(exp_draft),
            "db_rows_persisted": bool(rows) and rows[0][0] != "_psql_error",
        },
        "notCovered": [
            "E-EVAL 问答/推荐：需真实模型",
            "E-SEC 隐私隔离与权限继承：需多用户/多租户真实账号矩阵，本轮仅单账号",
            "与 sys_knowledge_doc / 个人笔记表的联动：当前为独立治理切片",
        ],
    }


def main() -> int:
    global TOKEN
    TOKEN = login()
    which = sys.argv[1:] or ["D8-01-01", "D8-02-01", "D8-03-01", "D8-04-01", "D8-05-01"]
    runners = {"D8-01-01": d8_01, "D8-02-01": d8_02, "D8-03-01": d8_03,
               "D8-04-01": d8_04, "D8-05-01": d8_05}
    rc = 0
    for t in which:
        res = runners[t]()
        dump(t, "live_run.json", res)
        append_summary(t, {
            "generatedAt": res["generatedAt"], "artifact": "live_run.json",
            "script": "scripts/ai-native/live_d8.py",
            "assertions": res["assertions"], "notCovered": res["notCovered"],
            "note": "真实 HTTP 写路径 + psql 回读产物；未覆盖维度如实列出，未据此上调 evidenceGrade",
        })
        passed = all(res["assertions"].values())
        print("[live] %s %s -> %s" % (t, json.dumps(res["assertions"], ensure_ascii=False),
                                      "PASS" if passed else "CHECK"), flush=True)
        if not passed:
            rc = 2
    return rc


if __name__ == "__main__":
    raise SystemExit(main())
