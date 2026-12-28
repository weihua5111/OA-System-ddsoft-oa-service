#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""IM AI-NATIVE 4.0 运行态严格验收（真实 8083 + 真实 PostgreSQL）。

覆盖：
  A. 鉴权边界（无 token / 非管理员账号）
  B. 21 个经典 REST 端点（/im/ai-native/*）真实读写 + 响应信封 sourceRefs/dataReady/notice
  C. 21 条 /action/invoke（QUERY/DRAFT/L1/L2：PENDING_CONFIRMATION→confirm→同 key 重放→幂等重放→DRY_RUN→参数校验）
  D. 数据库落库核对（6 张 im_ai_* 表、sys_event_outbox 5 类事件、sys_action_invocation、sys_action_hitl、im_ai_audit_log）
  E. 经典 REST 与 AI 路径同源一致性（同源结果对比）
  F. 时延测量（p50/p95/p99，对比 SLO p95=500ms）
  G. 输出 JSON Schema 校验（spec/schema/action/<action>.output.json）
所有数字来自真实测量，不伪造通过；结果写 JSON 报告。
"""
from __future__ import annotations

import json
import os
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

import psycopg2

ROOT = Path(__file__).resolve().parents[2]
BASE = os.environ.get("OA_AI_BASE", "http://127.0.0.1:8083")
OUT_JSON = Path(os.environ.get("IM_LIVE_OUT", str(ROOT / "flowengine-server" / "target" / "im_live_acceptance.json")))
LOGIN_BODY = {
    "clientId": "428a8310cd442757ae699df5d894f051",
    "grantType": "password",
    "tenantId": "000000",
    "username": "admin",
    "password": "admin123",
}
PG = dict(
    host=os.environ.get("PGHOST", "127.0.0.1"),
    port=int(os.environ.get("PGPORT", "5432")),
    dbname=os.environ.get("PGDATABASE", "postgres"),
    user=os.environ.get("PGUSER", "postgres"),
    password=os.environ.get("PGPASSWORD") or os.environ.get("D2_PG_PASSWORD") or "1258zaq",
)

CHECKS: list[dict] = []
PARTS: dict = {"timings": [], "schemaViolations": [], "entities": {}, "outcomes": {}}


def add(group: str, name: str, ok: bool, detail: str = "") -> bool:
    CHECKS.append({"group": group, "name": name, "ok": bool(ok), "detail": detail})
    mark = "PASS" if ok else "FAIL"
    line = f"[{mark}] {group}/{name}" + (f" :: {detail}" if detail else "")
    print(line.encode("ascii", "replace").decode("ascii"))
    return bool(ok)


def http(method: str, path: str, token: str | None = None, body: dict | None = None,
         timeout: float = 30.0, throttle: bool = True) -> dict:
    if throttle:
        time.sleep(0.05)
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    t0 = time.perf_counter()
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            raw = r.read().decode("utf-8", "replace")
            j = json.loads(raw) if raw else {}
            return {"http": r.status, "code": j.get("code") if isinstance(j, dict) else None,
                    "body": j, "ms": round((time.perf_counter() - t0) * 1000, 1)}
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        try:
            j = json.loads(raw)
        except ValueError:
            j = {"raw": raw[:400]}
        return {"http": e.code, "code": j.get("code") if isinstance(j, dict) else None,
                "body": j, "ms": round((time.perf_counter() - t0) * 1000, 1)}
    except Exception as e:  # noqa: BLE001
        return {"http": 0, "code": None, "body": {"error": f"{type(e).__name__}: {e}"}, "ms": 0.0}


def login(username: str = "admin", password: str = "admin123") -> tuple[str | None, dict]:
    body = dict(LOGIN_BODY)
    body["username"] = username
    body["password"] = password
    r = http("POST", "/auth/login", None, body, timeout=20, throttle=False)
    data = (r["body"] or {}).get("data") if isinstance(r["body"], dict) else None
    token = data.get("access_token") if isinstance(data, dict) else None
    return token, r


def ok200(r: dict) -> bool:
    return r.get("http") == 200 and r.get("code") == 200


def data_of(r: dict) -> dict:
    v = (r.get("body") or {}).get("data") if isinstance(r.get("body"), dict) else None
    return v if isinstance(v, dict) else {}


def msg_of(r: dict) -> str:
    """外层 R.msg 恒为「操作成功」，失败原因在 data.code/message（网关 outcome）；两者都带上便于定位。"""
    b = r.get("body") if isinstance(r.get("body"), dict) else {}
    outer = str(b.get("msg") or b.get("message") or b.get("error") or b.get("raw") or "")
    d = b.get("data") if isinstance(b.get("data"), dict) else {}
    inner = " ".join(str(d.get(k)) for k in ("code", "message") if d.get(k) not in (None, ""))
    text = (outer + (" " + inner if inner else "")).strip()
    return text[:240]


def envelope_check(group: str, name: str, d: dict) -> bool:
    """校验 sourceRefs/dataReady/notice 信封。"""
    problems = []
    if "sourceRefs" not in d:
        problems.append("missing sourceRefs")
    elif not isinstance(d.get("sourceRefs"), list) or len(d.get("sourceRefs")) == 0:
        problems.append(f"sourceRefs empty/not-list: {d.get('sourceRefs')!r}")
    else:
        for ref in d.get("sourceRefs"):
            if not isinstance(ref, dict) or not ref.get("type") or not ref.get("id"):
                problems.append(f"bad sourceRef: {ref!r}")
                break
    if "dataReady" not in d:
        problems.append("missing dataReady")
    elif not isinstance(d.get("dataReady"), bool):
        problems.append(f"dataReady not bool: {d.get('dataReady')!r}")
    if "notice" not in d:
        problems.append("missing notice")
    else:
        notice = d.get("notice")
        if d.get("dataReady") is False and not (isinstance(notice, str) and notice.strip()):
            problems.append(f"dataReady=false but notice empty: {notice!r}")
        if notice is not None and not isinstance(notice, str):
            problems.append(f"notice not string/null: {notice!r}")
    return add(group, name, not problems, "; ".join(problems) if problems else
               f"ready={d.get('dataReady')} refs={len(d.get('sourceRefs') or [])} notice={str(d.get('notice'))[:40]}")


# ---------------- 轻量 JSON Schema 校验 ----------------
def _type_ok(value, t: str) -> bool:
    if t == "object":
        return isinstance(value, dict)
    if t == "array":
        return isinstance(value, list)
    if t == "string":
        return isinstance(value, str)
    if t == "boolean":
        return isinstance(value, bool)
    if t == "integer":
        return isinstance(value, int) and not isinstance(value, bool)
    if t == "number":
        return isinstance(value, (int, float)) and not isinstance(value, bool)
    if t == "null":
        return value is None
    return True


def validate(value, schema: dict, path: str, errors: list[str], strict: bool = True) -> None:
    if not isinstance(schema, dict):
        return
    t = schema.get("type")
    if t is not None:
        types = t if isinstance(t, list) else [t]
        if not any(_type_ok(value, x) for x in types):
            if not strict and isinstance(value, str) and ("integer" in types or "number" in types):
                try:
                    float(value)
                    return
                except ValueError:
                    pass
            errors.append(f"{path}: expected type {t}, got {type(value).__name__} ({str(value)[:30]})")
            return
    if "enum" in schema and value not in schema["enum"]:
        errors.append(f"{path}: value {str(value)[:30]!r} not in enum {schema['enum']}")
    if isinstance(value, dict):
        for req in schema.get("required") or []:
            if req not in value:
                errors.append(f"{path}: missing required field '{req}'")
        props = schema.get("properties") or {}
        for k, sub in props.items():
            if k in value:
                validate(value[k], sub, f"{path}.{k}", errors, strict)
        if schema.get("additionalProperties") is False:
            extra = [k for k in value if k not in props]
            if extra:
                errors.append(f"{path}: additionalProperties not allowed: {extra[:5]}")
    if isinstance(value, list) and isinstance(schema.get("items"), dict):
        for i, item in enumerate(value[:20]):
            validate(item, schema["items"], f"{path}[{i}]", errors, strict)


def load_out_schema(action: str) -> dict | None:
    p = ROOT / "spec" / "schema" / "action" / f"{action}.output.json"
    if not p.is_file():
        return None
    return json.loads(p.read_text(encoding="utf-8"))


def schema_check(group: str, action: str, payload: dict, label: str) -> None:
    schema = load_out_schema(action)
    if schema is None:
        add(group, f"{label} schema exists", False, f"missing output schema for {action}")
        return
    errs: list[str] = []
    validate(payload, schema, "$", errs, strict=True)
    if errs:
        PARTS["schemaViolations"].append({"action": action, "label": label, "errors": errs[:8]})
    add(group, f"{label} matches output schema", not errs, "; ".join(errs[:4]) if errs else "ok")


def load_action_slo(action: str) -> dict:
    p = ROOT / "spec" / "actions" / f"{action}.json"
    if not p.is_file():
        return {"p95_ms": 500, "p99_ms": 1500}
    try:
        return (json.loads(p.read_text(encoding="utf-8")).get("slo") or {})
    except ValueError:
        return {"p95_ms": 500, "p99_ms": 1500}


def failure_envelope_check(group: str, name: str, r: dict, http_status: int, error_code: str,
                           request_key: str | None = None) -> bool:
    """规范 §11.3 / §16.6：失败响应不得 code=200 假成功；HTTP 状态与错误码映射一致，
    外层 code 非 200（等于映射后的 HTTP 状态），外层 msg 以 [ERROR_CODE] 开头，
    data 含 errorCode / traceId / fieldErrors。"""
    b = r.get("body") if isinstance(r.get("body"), dict) else {}
    msg = str(b.get("msg") or b.get("message") or "")
    d = data_of(r)
    problems = []
    if r.get("http") != http_status:
        problems.append(f"http={r.get('http')} expect={http_status}")
    if r.get("code") == 200 or b.get("code") == 200:
        problems.append("outer code=200 (fake success)")
    if b.get("code") != http_status:
        problems.append(f"outer code={b.get('code')} expect={http_status}")
    if not msg.startswith(f"[{error_code}]"):
        problems.append(f"msg prefix mismatch: {msg[:80]!r}")
    if d.get("errorCode") != error_code:
        problems.append(f"data.errorCode={d.get('errorCode')!r} expect={error_code}")
    if not d.get("traceId"):
        problems.append("missing data.traceId")
    elif request_key and str(d.get("traceId")) != str(request_key):
        problems.append(f"data.traceId={d.get('traceId')!r} expect={request_key}")
    if not isinstance(d.get("fieldErrors"), list):
        problems.append(f"data.fieldErrors={d.get('fieldErrors')!r}")
    return add(group, name, not problems, "; ".join(problems) if problems else
               f"http={r['http']} code={r['code']} errorCode={error_code} traceId={d.get('traceId')} msg={msg[:80]}")


def db_scalar(conn, sql: str, params: tuple = ()) -> int:
    cur = conn.cursor()
    cur.execute(sql, params)
    row = cur.fetchone()
    return int(row[0]) if row and row[0] is not None else 0


def invoke(token: str, action: str, args: dict, request_key: str, *,
           agent: bool = False, confirm_code: str | None = None, dry_run: bool = False,
           caller: str = "im-live-acceptance") -> dict:
    body = {"action": action, "args": args, "requestKey": request_key, "caller": caller,
            "agent": agent, "dryRun": dry_run}
    if confirm_code:
        body["confirmCode"] = confirm_code
    return http("POST", "/action/invoke", token, body, timeout=40)


def main() -> int:
    tag = str(int(time.time()))
    report = {"startedAt": time.strftime("%Y-%m-%dT%H:%M:%S"), "base": BASE, "tag": tag}
    conn = psycopg2.connect(connect_timeout=8, **PG)
    conn.autocommit = True

    # ---------- A. 鉴权 ----------
    r = http("GET", "/im/ai-native/unread/aggregate?limit=2", None)
    add("A-auth", "no-token classic rejected", r["http"] in (401, 403), f"http={r['http']} code={r['code']}")
    r = http("POST", "/action/invoke", None, {"action": "im.faq.list", "args": {}, "requestKey": "x"})
    add("A-auth", "no-token action/invoke rejected", r["http"] in (401, 403), f"http={r['http']} code={r['code']}")
    r = http("GET", "/im/ai-native/unread/aggregate?limit=2", "not-a-real-token")
    add("A-auth", "bad-token rejected", r["http"] in (401, 403), f"http={r['http']} code={r['code']}")

    token, lr = login()
    add("A-auth", "admin login", bool(token), f"http={lr['http']} code={lr['code']}")
    if not token:
        print("admin login failed; abort")
        OUT_JSON.write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
        return 2

    # 非管理员普通账号（真实角色 3「本部门及以下」，复用 admin 口令哈希，仅用于本次验收，结束即清理）
    probe_uid = 8700000000000000000 + int(tag[-6:])
    probe_name = f"im_accept_u_{tag[-6:]}"
    nogrant_uid = probe_uid + 1
    nogrant_name = f"im_accept_nogrant_{tag[-6:]}"
    nogrant_role = 8710000000000000000 + int(tag[-6:])
    probe_cleanup = {"users": [probe_uid, nogrant_uid], "roles": [nogrant_role]}
    cur = conn.cursor()
    cur.execute("select password from sys_user where user_id=1")
    admin_pwd_hash = cur.fetchone()[0]
    now_ts = time.strftime("%Y-%m-%d %H:%M:%S")
    for uid, uname, nick in ((probe_uid, probe_name, f"验收普通用户{tag[-6:]}"),
                             (nogrant_uid, nogrant_name, f"验收无权限用户{tag[-6:]}")):
        cur.execute("insert into sys_user (user_id, tenant_id, dept_id, user_name, nick_name, password, status, del_flag, "
                    "create_dept, create_by, create_time, update_by, update_time, remark) "
                    "values (%s,'000000',100,%s,%s,%s,'0','0',100,'1',%s,'1',%s,'im live acceptance probe')",
                    (uid, uname, nick, admin_pwd_hash, now_ts, now_ts))
    cur.execute("insert into sys_user_role (user_id, role_id) values (%s, 3)", (probe_uid,))
    # 无任何菜单/权限的临时角色，用于验证未授权账号仍被 403 拒绝（权限边界不能被迁移放宽）
    cur.execute("insert into sys_role (role_id, tenant_id, role_name, role_key, role_sort, data_scope, status, del_flag, "
                "create_by, create_time, remark) values (%s,'000000',%s,%s,99,'1','0','0',1,%s,'im acceptance no-grant role')",
                (nogrant_role, f"验收无权限角色{tag[-6:]}", f"im_nogrant_{tag[-6:]}", now_ts))
    cur.execute("insert into sys_user_role (user_id, role_id) values (%s, %s)", (nogrant_uid, nogrant_role))
    user_token, ur = login(probe_name, "admin123")
    add("A-auth", "non-admin(role3) login", bool(user_token), f"http={ur['http']} code={ur['code']} msg={msg_of(ur)[:100]}")
    PARTS["nonAdmin"] = {}
    if user_token:
        r = http("GET", "/im/ai-native/faq/list", user_token)
        PARTS["nonAdmin"]["classicFaqList"] = {"http": r["http"], "code": r["code"], "msg": msg_of(r)}
        r2 = invoke(user_token, "im.faq.list", {}, f"im-live-nonadmin-{tag}")
        PARTS["nonAdmin"]["invokeFaqList"] = {"http": r2["http"], "code": r2["code"], "msg": msg_of(r2)}
        r3 = http("GET", "/im/ai-native/governance", user_token)
        PARTS["nonAdmin"]["governance"] = {"http": r3["http"], "code": r3["code"], "msg": msg_of(r3)}
        add("A-auth", "non-admin classic /im/ai-native/faq/list usable",
            ok200(r), f"http={r['http']} code={r['code']} msg={msg_of(r)[:120]}")
        add("A-auth", "non-admin /action/invoke im.faq.list usable",
            ok200(r2) and data_of(r2).get("status") == "SUCCESS",
            f"http={r2['http']} code={r2['code']} status={data_of(r2).get('status')} msg={msg_of(r2)[:140]}")
        add("A-auth", "non-admin classic /im/ai-native/governance usable",
            ok200(r3), f"http={r3['http']} code={r3['code']} msg={msg_of(r3)[:120]}")
    # 无任何权限的账号：经典 REST 与 /action/invoke 必须被拒绝（403）
    nogrant_token, nr = login(nogrant_name, "admin123")
    if nogrant_token:
        rn = http("GET", "/im/ai-native/faq/list", nogrant_token)
        rn2 = invoke(nogrant_token, "im.faq.list", {}, f"im-live-nogrant-{tag}")
        PARTS["nonAdmin"]["noGrantClassic"] = {"http": rn["http"], "code": rn["code"], "msg": msg_of(rn)}
        PARTS["nonAdmin"]["noGrantInvoke"] = {"http": rn2["http"], "code": rn2["code"], "msg": msg_of(rn2)}
        add("A-auth", "no-permission classic rejected 403",
            rn["http"] == 403 or rn["code"] == 403, f"http={rn['http']} code={rn['code']} msg={msg_of(rn)[:120]}")
        add("A-auth", "no-permission /action/invoke rejected 403",
            rn2["http"] == 403 or rn2["code"] == 403,
            f"http={rn2['http']} code={rn2['code']} msg={msg_of(rn2)[:120]}")
    else:
        add("A-auth", "no-permission probe login", False, f"http={nr['http']} code={nr['code']} msg={msg_of(nr)[:100]}")

    # ---------- B. 经典 REST 21 端点 ----------
    entities: dict = {}

    def classic_read(label: str, method: str, path: str, body: dict | None = None, action: str | None = None) -> dict:
        r = http(method, path, token, body)
        PARTS["timings"].append({"label": f"classic:{label}", "ms": r["ms"]})
        ok = ok200(r)
        add("B-classic", f"{label} 200", ok, f"http={r['http']} code={r['code']} ms={r['ms']} msg={msg_of(r)[:120]}")
        d = data_of(r)
        if ok:
            envelope_check("B-classic", f"{label} envelope", d)
            if action:
                schema_check("B-classic", action, d, f"{label} output")
        return d

    d_unread = classic_read("GET /unread/aggregate", "GET", "/im/ai-native/unread/aggregate?limit=5", action="im.unread.aggregate")
    d_todos0 = classic_read("GET /todos/persisted", "GET", "/im/ai-native/todos/persisted?limit=10", action="im.todo.list")
    d_digsub0 = classic_read("GET /digest/sub", "GET", "/im/ai-native/digest/sub", action="im.digest.sub.get")
    d_dighist0 = classic_read("GET /digest/history", "GET", "/im/ai-native/digest/history?limit=5", action="im.digest.history")
    d_rules0 = classic_read("GET /takeover/rules", "GET", "/im/ai-native/takeover/rules", action="im.takeover.rule.list")
    d_audit0 = classic_read("GET /audit/list", "GET", "/im/ai-native/audit/list?limit=5", action="im.ai.audit.list")
    d_faq0 = classic_read("GET /faq/list", "GET", "/im/ai-native/faq/list", action="im.faq.list")
    d_rec = classic_read("GET /recommend-reply", "GET",
                         "/im/ai-native/recommend-reply?sessionId=1_3&sessionType=group&query=%E6%8A%A5%E9%94%80&limit=3",
                         action="im.reply.recommend")
    d_digest = classic_read("POST /digest", "POST", "/im/ai-native/digest", {"useModel": False, "limit": 5},
                            action="im.digest.generate")
    d_draft = classic_read("POST /faq/ai-draft", "POST", "/im/ai-native/faq/ai-draft",
                           {"question": "在线验收：差旅报销需要什么材料", "context": "财务制度"}, action="im.faq.draft")

    # ---- 写：FAQ save -> hit -> list -> delete ----
    question = f"在线验收FAQ-{tag}-差旅报销材料"
    r_save = http("POST", "/im/ai-native/faq/save", token,
                  {"question": question, "answer": "提交报销单并附发票", "keywords": "在线验收,报销",
                   "category": "财务", "enabled": True})
    add("B-classic", "POST /faq/save 200", ok200(r_save), f"http={r_save['http']} code={r_save['code']} msg={msg_of(r_save)[:120]}")
    d_faqsave = data_of(r_save)
    envelope_check("B-classic", "POST /faq/save envelope", d_faqsave)
    schema_check("B-classic", "im.faq.save", d_faqsave, "POST /faq/save output")
    faq_id = (d_faqsave.get("faq") or {}).get("id")
    entities["faqId"] = faq_id
    add("B-classic", "POST /faq/save persisted row",
        faq_id is not None and db_scalar(conn, "select count(*) from im_ai_faq where id=%s", (int(faq_id),)) == 1,
        f"faqId={faq_id}")

    r = http("GET", "/im/ai-native/faq/list?keyword=" + urllib.request.quote("在线验收"), token)
    d_faql = data_of(r)
    add("B-classic", "GET /faq/list finds saved faq",
        ok200(r) and any(str((it or {}).get("id")) == str(faq_id) for it in (d_faql.get("items") or [])),
        f"count={d_faql.get('count')}")
    envelope_check("B-classic", "GET /faq/list(after save) envelope", d_faql)
    d_faqlist = d_faql

    r = http("POST", "/im/ai-native/faq/hit", token, {"id": faq_id})
    d_hit = data_of(r)
    add("B-classic", "POST /faq/hit 200", ok200(r), f"http={r['http']} code={r['code']} msg={msg_of(r)[:120]}")
    envelope_check("B-classic", "POST /faq/hit envelope", d_hit)
    schema_check("B-classic", "im.faq.hit", d_hit, "POST /faq/hit output")
    hit_count = db_scalar(conn, "select coalesce(max(hit_count),0) from im_ai_faq where id=%s", (int(faq_id),)) if faq_id else 0
    add("B-classic", "faq.hit incremented hit_count in DB", hit_count >= 1, f"hit_count={hit_count}")

    # ---- 写：todo persist -> list -> schedule -> complete -> remove ----
    r = http("POST", "/im/ai-native/todos/persist", token,
             {"sessionId": "1_3", "sessionType": "group", "sessionName": "研发群",
              "content": f"在线验收待办-{tag}-提交周报"})
    d_tp = data_of(r)
    add("B-classic", "POST /todos/persist 200", ok200(r), f"http={r['http']} code={r['code']} msg={msg_of(r)[:120]}")
    envelope_check("B-classic", "POST /todos/persist envelope", d_tp)
    schema_check("B-classic", "im.todo.persist", d_tp, "POST /todos/persist output")
    todo_id = (d_tp.get("todo") or {}).get("id")
    entities["todoId"] = todo_id
    add("B-classic", "POST /todos/persist persisted row",
        todo_id is not None and db_scalar(conn, "select count(*) from im_ai_todo where id=%s", (int(todo_id),)) == 1,
        f"todoId={todo_id}")

    r = http("GET", "/im/ai-native/todos/persisted?limit=20", token)
    d_tl = data_of(r)
    add("B-classic", "GET /todos/persisted finds saved todo",
        ok200(r) and any(str((it or {}).get("id")) == str(todo_id) for it in (d_tl.get("items") or [])),
        f"count={d_tl.get('count')}")
    envelope_check("B-classic", "GET /todos/persisted(after save) envelope", d_tl)

    r = http("POST", "/im/ai-native/todos/to-schedule", token,
             {"id": todo_id, "startAt": "2026-12-29 09:00:00", "endAt": "2026-12-29 10:00:00"})
    d_ts = data_of(r)
    add("B-classic", "POST /todos/to-schedule 200", ok200(r),
        f"http={r['http']} code={r['code']} msg={msg_of(r)[:120]}")
    envelope_check("B-classic", "POST /todos/to-schedule envelope", d_ts)
    schema_check("B-classic", "im.todo.schedule", d_ts, "POST /todos/to-schedule output")
    st = db_scalar(conn, "select count(*) from im_ai_todo where id=%s and status='SCHEDULED'", (int(todo_id),)) if todo_id else 0
    add("B-classic", "todo.schedule persisted status=SCHEDULED", st == 1, f"scheduledRows={st}")

    r = http("POST", "/im/ai-native/todos/complete", token, {"id": todo_id})
    d_tc = data_of(r)
    add("B-classic", "POST /todos/complete 200", ok200(r), f"http={r['http']} code={r['code']} msg={msg_of(r)[:120]}")
    envelope_check("B-classic", "POST /todos/complete envelope", d_tc)
    schema_check("B-classic", "im.todo.complete", d_tc, "POST /todos/complete output")
    st2 = db_scalar(conn, "select count(*) from im_ai_todo where id=%s and status='DONE'", (int(todo_id),)) if todo_id else 0
    add("B-classic", "todo.complete persisted status=DONE", st2 == 1, f"doneRows={st2}")

    r = http("POST", "/im/ai-native/todos/remove", token, {"id": todo_id})
    d_tr = data_of(r)
    add("B-classic", "POST /todos/remove 200", ok200(r), f"http={r['http']} code={r['code']} msg={msg_of(r)[:120]}")
    envelope_check("B-classic", "POST /todos/remove envelope", d_tr)
    schema_check("B-classic", "im.todo.remove", d_tr, "POST /todos/remove output")
    gone = db_scalar(conn, "select count(*) from im_ai_todo where id=%s", (int(todo_id),)) if todo_id else 0
    add("B-classic", "todo.remove deleted row", gone == 0, f"remaining={gone}")

    # ---- 写：digest sub save/get + digest check ----
    r = http("POST", "/im/ai-native/digest/sub/save", token, {"enabled": True, "runHour": 9})
    d_ds = data_of(r)
    add("B-classic", "POST /digest/sub/save 200", ok200(r), f"http={r['http']} code={r['code']} msg={msg_of(r)[:120]}")
    envelope_check("B-classic", "POST /digest/sub/save envelope", d_ds)
    schema_check("B-classic", "im.digest.sub.save", d_ds, "POST /digest/sub/save output")
    sub_rows = db_scalar(conn, "select count(*) from im_ai_digest_sub where user_id=1 and tenant_id='000000'")
    add("B-classic", "digest.sub.save persisted row", sub_rows >= 1, f"rows={sub_rows}")

    d_dsget = classic_read("GET /digest/sub(after save)", "GET", "/im/ai-native/digest/sub", action="im.digest.sub.get")
    add("B-classic", "digest.sub.get reflects enabled",
        d_dsget.get("enabled") is True and str(d_dsget.get("runHour")) == "9",
        f"enabled={d_dsget.get('enabled')} runHour={d_dsget.get('runHour')} dataReady={d_dsget.get('dataReady')}")

    r = http("POST", "/im/ai-native/digest/check", token, {})
    d_dc = data_of(r)
    add("B-classic", "POST /digest/check 200", ok200(r), f"http={r['http']} code={r['code']} msg={msg_of(r)[:120]}")
    envelope_check("B-classic", "POST /digest/check envelope", d_dc)
    schema_check("B-classic", "im.digest.check", d_dc, "POST /digest/check output")
    r = http("GET", "/im/ai-native/digest/history?limit=10", token)
    d_dh = data_of(r)
    add("B-classic", "GET /digest/history 200", ok200(r), f"http={r['http']} code={r['code']}")
    envelope_check("B-classic", "GET /digest/history(after) envelope", d_dh)
    schema_check("B-classic", "im.digest.history", d_dh, "GET /digest/history output")

    # ---- 写：takeover rule save/list/delete ----
    r = http("POST", "/im/ai-native/takeover/rules/save", token,
             {"keyword": f"在线验收急事{tag}", "action": "REMIND", "enabled": True})
    d_rs = data_of(r)
    add("B-classic", "POST /takeover/rules/save 200", ok200(r), f"http={r['http']} code={r['code']} msg={msg_of(r)[:120]}")
    envelope_check("B-classic", "POST /takeover/rules/save envelope", d_rs)
    schema_check("B-classic", "im.takeover.rule.save", d_rs, "POST /takeover/rules/save output")
    rule_id = (d_rs.get("rule") or {}).get("id")
    entities["ruleId"] = rule_id
    add("B-classic", "POST /takeover/rules/save persisted row",
        rule_id is not None and db_scalar(conn, "select count(*) from im_ai_takeover_rule where id=%s", (int(rule_id),)) == 1,
        f"ruleId={rule_id}")

    d_rl = classic_read("GET /takeover/rules(after save)", "GET", "/im/ai-native/takeover/rules", action="im.takeover.rule.list")
    add("B-classic", "GET /takeover/rules finds saved rule",
        any(str((it or {}).get("id")) == str(rule_id) for it in (d_rl.get("items") or [])), f"count={d_rl.get('count')}")

    r = http("POST", "/im/ai-native/takeover/rules/delete", token, {"id": rule_id})
    d_rd = data_of(r)
    add("B-classic", "POST /takeover/rules/delete 200", ok200(r), f"http={r['http']} code={r['code']} msg={msg_of(r)[:120]}")
    envelope_check("B-classic", "POST /takeover/rules/delete envelope", d_rd)
    schema_check("B-classic", "im.takeover.rule.delete", d_rd, "POST /takeover/rules/delete output")
    add("B-classic", "takeover rule deleted from DB",
        rule_id is not None and db_scalar(conn, "select count(*) from im_ai_takeover_rule where id=%s", (int(rule_id),)) == 0,
        f"ruleId={rule_id}")

    d_audit1 = classic_read("GET /audit/list(after writes)", "GET", "/im/ai-native/audit/list?limit=10",
                            action="im.ai.audit.list")
    audit_rows = db_scalar(conn, "select count(*) from im_ai_audit_log")
    add("B-classic", "im_ai_audit_log recorded writes", audit_rows >= 1, f"rows={audit_rows} apiCount={d_audit1.get('count')}")

    # ---- 写：faq delete ----
    r = http("POST", "/im/ai-native/faq/delete", token, {"id": faq_id})
    d_fd = data_of(r)
    add("B-classic", "POST /faq/delete 200", ok200(r), f"http={r['http']} code={r['code']} msg={msg_of(r)[:120]}")
    envelope_check("B-classic", "POST /faq/delete envelope", d_fd)
    schema_check("B-classic", "im.faq.delete", d_fd, "POST /faq/delete output")
    add("B-classic", "faq.delete removed row",
        faq_id is not None and db_scalar(conn, "select count(*) from im_ai_faq where id=%s", (int(faq_id),)) == 0,
        f"faqId={faq_id}")

    # ---------- C. /action/invoke 21 条 ----------
    outcomes: dict = {}

    # C1 QUERY L0 (9)
    query_cases = [
        ("im.unread.aggregate", {"limit": 5}),
        ("im.todo.list", {"limit": 10}),
        ("im.digest.generate", {"useModel": False, "limit": 5}),
        ("im.digest.sub.get", {}),
        ("im.digest.history", {"limit": 5}),
        ("im.takeover.rule.list", {}),
        ("im.ai.audit.list", {"limit": 5}),
        ("im.faq.list", {}),
        ("im.reply.recommend", {"sessionId": "1_3", "sessionType": "group", "query": "报销", "limit": 3}),
    ]
    for action, args in query_cases:
        key = f"im-live-q-{action}-{tag}"
        r = invoke(token, action, args, key)
        o = data_of(r)
        outcomes[action] = o
        PARTS["outcomes"][action] = o
        res = o.get("result") if isinstance(o.get("result"), dict) else {}
        ok = ok200(r) and o.get("status") == "SUCCESS" and bool(res)
        add("C-ai", f"{action} SUCCESS", ok,
            f"http={r['http']} code={r['code']} status={o.get('status')} ms={r['ms']} msg={msg_of(r)[:100]}")
        if ok:
            add("C-ai", f"{action} confirmation=NOT_REQUIRED", o.get("confirmation") == "NOT_REQUIRED",
                f"confirmation={o.get('confirmation')}")
            add("C-ai", f"{action} eventsPublished=[]", o.get("eventsPublished") in ([], None),
                f"events={o.get('eventsPublished')}")
            envelope_check("C-ai", f"{action} result envelope", res)
            schema_check("C-ai", action, res, f"invoke {action} result")

    # C2 DRAFT L1 (im.faq.draft)
    # 后端异步化性能治理：请求线程有界等待（<=250ms），冷启动首次调用返回 pending=true + retryAfterMs，
    # 客户端按 retryAfterMs 重试即可命中后台在途结果/缓存；验收在此轮询直到拿到最终结果（超时/降级亦可观测），
    # 轮询上限 28s 覆盖单端点 12s 超时 × 2 端点故障转移的最坏情况。
    draft_args = {"question": "在线验收：差旅报销标准是什么", "context": "财务制度"}
    draft_latencies = []
    r = invoke(token, "im.faq.draft", draft_args, f"im-live-d-faq-{tag}")
    draft_latencies.append(r["ms"])
    o = data_of(r)
    res = o.get("result") if isinstance(o.get("result"), dict) else {}
    draft_pending_seen = res.get("pending") is True
    draft_polls = 0
    draft_retry_ms = float(res.get("retryAfterMs") or 500) if isinstance(res.get("retryAfterMs"), (int, float)) else 500.0
    draft_deadline = time.time() + 28.0
    while res.get("pending") is True and time.time() < draft_deadline:
        draft_polls += 1
        time.sleep(max(0.25, draft_retry_ms / 1000.0))
        r = invoke(token, "im.faq.draft", draft_args, f"im-live-d-faq-{tag}-p{draft_polls}")
        draft_latencies.append(r["ms"])
        o = data_of(r)
        res = o.get("result") if isinstance(o.get("result"), dict) else {}
    PARTS["outcomes"]["im.faq.draft"] = o
    PARTS["draftAsync"] = {
        "pendingSeen": draft_pending_seen, "polls": draft_polls,
        "latenciesMs": draft_latencies, "maxMs": max(draft_latencies) if draft_latencies else None,
        "finalPending": res.get("pending"), "modelLive": res.get("modelLive"), "degraded": res.get("degraded"),
    }
    ok = ok200(r) and o.get("status") == "SUCCESS"
    add("C-ai", "im.faq.draft SUCCESS", ok,
        f"status={o.get('status')} pendingSeen={draft_pending_seen} polls={draft_polls} maxMs={max(draft_latencies) if draft_latencies else None} msg={msg_of(r)[:100]}")
    if ok:
        add("C-ai", "im.faq.draft no confirmation", o.get("confirmation") == "NOT_REQUIRED", str(o.get("confirmation")))
        draft_sorted = sorted(draft_latencies)
        draft_p95 = draft_sorted[max(0, int(round(len(draft_sorted) * 0.95)) - 1)] if draft_sorted else None
        add("C-ai", "im.faq.draft bounded wait (p95<=500ms)",
            draft_p95 is not None and draft_p95 <= 500,
            f"n={len(draft_sorted)} p95={draft_p95}ms max={max(draft_sorted) if draft_sorted else None}ms latencies={draft_latencies}")
        add("C-ai", "im.faq.draft resolves after pending (no permanent pending)",
            res.get("pending") is not True and (res.get("modelLive") is True or res.get("degraded") is True),
            f"pending={res.get('pending')} modelLive={res.get('modelLive')} degraded={res.get('degraded')} answerLen={len(str(res.get('answer') or ''))}")
        envelope_check("C-ai", "im.faq.draft result envelope", res)
        schema_check("C-ai", "im.faq.draft", res, "invoke im.faq.draft result")

    # C3 COMMAND L1: im.faq.hit / im.digest.check
    # 需先有 FAQ 行（通过 AI 路径 faq.save 创建，同时验证 L2）
    def run_l2(action: str, args: dict, event_type: str | None, label: str) -> dict:
        key = f"im-live-l2-{action}-{tag}"
        # dryRun
        dr = invoke(token, action, args, f"{key}-dry", dry_run=True)
        dro = data_of(dr)
        add("C-ai", f"{label} dryRun -> DRY_RUN",
            ok200(dr) and dro.get("status") == "DRY_RUN" and dro.get("sideEffects") is False,
            f"status={dro.get('status')} msg={msg_of(dr)[:100]}")
        # real invoke -> PENDING_CONFIRMATION
        r1 = invoke(token, action, args, key)
        o1 = data_of(r1)
        pend_ok = ok200(r1) and o1.get("status") == "PENDING_CONFIRMATION" and o1.get("hitlId") and o1.get("confirmCode")
        add("C-ai", f"{label} L2 -> PENDING_CONFIRMATION", bool(pend_ok),
            f"status={o1.get('status')} hitlId={o1.get('hitlId')} state={o1.get('state')} msg={msg_of(r1)[:100]}")
        if not pend_ok:
            return {"error": "no pending", "outcome": o1}
        hitl_id = o1.get("hitlId")
        confirm_code = o1.get("confirmCode")
        # wrong confirmCode rejected
        bad = invoke(token, action, args, key, confirm_code="00000000-0000-0000-0000-000000000000")
        bo = data_of(bad)
        add("C-ai", f"{label} wrong confirmCode rejected",
            not (ok200(bad) and bo.get("status") == "SUCCESS"), f"status={bo.get('status')} msg={msg_of(bad)[:100]}")
        # confirm
        c = http("POST", f"/action/hitl/{hitl_id}/confirm", token, {"decision": "APPROVE"})
        add("C-ai", f"{label} hitl confirm 200", ok200(c), f"http={c['http']} code={c['code']} msg={msg_of(c)[:100]}")
        # replay same key + confirmCode
        r2 = invoke(token, action, args, key, confirm_code=confirm_code)
        o2 = data_of(r2)
        res = o2.get("result") if isinstance(o2.get("result"), dict) else {}
        ok2 = ok200(r2) and o2.get("status") == "SUCCESS"
        add("C-ai", f"{label} replay -> SUCCESS", ok2,
            f"status={o2.get('status')} confirmation={o2.get('confirmation')} "
            f"events={o2.get('eventsPublished')} idempotent={o2.get('idempotentReplay')} msg={msg_of(r2)[:100]}")
        if ok2:
            add("C-ai", f"{label} confirmation=CONFIRMED", o2.get("confirmation") == "CONFIRMED", str(o2.get("confirmation")))
            if event_type:
                add("C-ai", f"{label} eventsPublished contains {event_type}",
                    isinstance(o2.get("eventsPublished"), list) and event_type in o2.get("eventsPublished"),
                    f"events={o2.get('eventsPublished')}")
            envelope_check("C-ai", f"{label} result envelope", res)
            schema_check("C-ai", action, res, f"invoke {label} result")
            inv_id = o2.get("invocationId")
            # idempotent replay
            r3 = invoke(token, action, args, key, confirm_code=confirm_code)
            o3 = data_of(r3)
            add("C-ai", f"{label} idempotent replay",
                ok200(r3) and o3.get("status") == "SUCCESS" and o3.get("idempotentReplay") is True
                and str(o3.get("invocationId")) == str(inv_id),
                f"status={o3.get('status')} idempotent={o3.get('idempotentReplay')} inv={o3.get('invocationId')}")
            if event_type:
                n = db_scalar(conn, "select count(*) from sys_event_outbox where correlation_id=%s and event_type=%s",
                              (key, event_type))
                add("C-ai", f"{label} outbox row event={event_type}", n >= 1, f"rows={n} correlation={key}")
            inv_status = ""
            cur = conn.cursor()
            cur.execute("select status from sys_action_invocation where invocation_id=%s",
                        (int(inv_id) if inv_id is not None else -1,))
            row = cur.fetchone()
            inv_status = row[0] if row else "missing"
            add("C-ai", f"{label} sys_action_invocation SUCCESS", inv_status == "SUCCESS", f"status={inv_status}")
            cur.execute("select state from sys_action_hitl where hitl_id=%s", (int(hitl_id),))
            hrow = cur.fetchone()
            add("C-ai", f"{label} sys_action_hitl APPROVED", hrow is not None and hrow[0] in ("APPROVED", "APPROVE", "CONFIRMED"),
                f"state={hrow[0] if hrow else 'missing'}")
        return {"key": key, "hitlId": hitl_id, "outcome": o2, "result": res}

    # 先经 AI 路径建 FAQ（L2）→ 再 hit (L1) → 再删除
    ai_faq = run_l2("im.faq.save",
                    {"question": f"AI路径FAQ-{tag}-差旅标准", "answer": "按公司差旅制度执行", "keywords": "在线验收,差旅",
                     "category": "财务", "enabled": True}, "ImAiFaqChanged", "im.faq.save")
    ai_faq_id = ((ai_faq.get("result") or {}).get("faq") or {}).get("id")
    entities["aiFaqId"] = ai_faq_id
    add("C-ai", "im.faq.save row persisted",
        ai_faq_id is not None and db_scalar(conn, "select count(*) from im_ai_faq where id=%s", (int(ai_faq_id),)) == 1,
        f"id={ai_faq_id}")
    if ai_faq_id is not None:
        # L1: faq.hit 不需要确认（此处显式传数字 id；im.faq.delete 传响应里的字符串 id，两者都要被接受）
        r = invoke(token, "im.faq.hit", {"id": int(ai_faq_id)}, f"im-live-l1-faqhit-{tag}")
        o = data_of(r)
        res = o.get("result") if isinstance(o.get("result"), dict) else {}
        l1_ok = ok200(r) and o.get("status") == "SUCCESS"
        add("C-ai", "im.faq.hit L1 SUCCESS without confirm", l1_ok,
            f"status={o.get('status')} confirmation={o.get('confirmation')} msg={msg_of(r)[:140]}")
        if l1_ok:
            add("C-ai", "im.faq.hit confirmation=NOT_REQUIRED", o.get("confirmation") == "NOT_REQUIRED", str(o.get("confirmation")))
            add("C-ai", "im.faq.hit eventsPublished contains ImAiFaqChanged",
                isinstance(o.get("eventsPublished"), list) and "ImAiFaqChanged" in o.get("eventsPublished"),
                str(o.get("eventsPublished")))
            envelope_check("C-ai", "im.faq.hit result envelope", res)
            schema_check("C-ai", "im.faq.hit", res, "invoke im.faq.hit result")
            n = db_scalar(conn, "select count(*) from sys_event_outbox where correlation_id=%s and event_type=%s",
                          (f"im-live-l1-faqhit-{tag}", "ImAiFaqChanged"))
            add("C-ai", "im.faq.hit outbox ImAiFaqChanged", n >= 1, f"rows={n}")
            # 审计缺口修复验证：每次调用（含 L1/0 行命中）都要写 im_ai_audit_log
            an = db_scalar(conn, "select count(*) from im_ai_audit_log where action='im.ai.faq.hit' "
                                 "and detail like %s", (f"faqId={int(ai_faq_id)}%",))
            add("C-ai", "im.faq.hit wrote im_ai_audit_log", an >= 1, f"rows={an}")
        # 不存在的 FAQ：不得伪成功（dataReady=false + notice 非空）
        r = invoke(token, "im.faq.hit", {"id": 999999999}, f"im-live-l1-faqhit-missing-{tag}")
        o = data_of(r)
        res = o.get("result") if isinstance(o.get("result"), dict) else {}
        add("C-ai", "im.faq.hit nonexistent -> dataReady=false + notice",
            ok200(r) and o.get("status") == "SUCCESS" and res.get("dataReady") is False
            and bool(str(res.get("notice") or "").strip()),
            f"status={o.get('status')} dataReady={res.get('dataReady')} notice={str(res.get('notice'))[:80]}")

    # L1: digest.check
    r = invoke(token, "im.digest.check", {}, f"im-live-l1-digestcheck-{tag}")
    o = data_of(r)
    res = o.get("result") if isinstance(o.get("result"), dict) else {}
    l1_ok = ok200(r) and o.get("status") == "SUCCESS"
    add("C-ai", "im.digest.check L1 SUCCESS without confirm", l1_ok,
        f"status={o.get('status')} confirmation={o.get('confirmation')} msg={msg_of(r)[:100]}")
    if l1_ok:
        add("C-ai", "im.digest.check eventsPublished contains ImAiDigestChanged",
            isinstance(o.get("eventsPublished"), list) and "ImAiDigestChanged" in o.get("eventsPublished"),
            str(o.get("eventsPublished")))
        envelope_check("C-ai", "im.digest.check result envelope", res)
        schema_check("C-ai", "im.digest.check", res, "invoke im.digest.check result")
        n = db_scalar(conn, "select count(*) from sys_event_outbox where correlation_id=%s and event_type=%s",
                      (f"im-live-l1-digestcheck-{tag}", "ImAiDigestChanged"))
        add("C-ai", "im.digest.check outbox ImAiDigestChanged", n >= 1, f"rows={n}")
        # 审计缺口修复验证：digest.check 的提前返回分支（未开启/未到期/今日已生成）也必须留审计
        dca = db_scalar(conn, "select count(*) from im_ai_audit_log where action in "
                              "('im.ai.digest.check','im.ai.digest.scheduled') and created_at >= now() - interval '5 minutes'")
        add("C-ai", "im.digest.check wrote im_ai_audit_log", dca >= 1, f"rows={dca}")

    # 其余 L2 写动作
    ai_todo = run_l2("im.todo.persist",
                     {"sessionId": "1_3", "sessionType": "group", "sessionName": "研发群",
                      "content": f"AI路径待办-{tag}-准备评审材料"}, "ImAiTodoChanged", "im.todo.persist")
    ai_todo_id = ((ai_todo.get("result") or {}).get("todo") or {}).get("id")
    entities["aiTodoId"] = ai_todo_id
    add("C-ai", "im.todo.persist row persisted",
        ai_todo_id is not None and db_scalar(conn, "select count(*) from im_ai_todo where id=%s", (int(ai_todo_id),)) == 1,
        f"id={ai_todo_id}")
    if ai_todo_id is None:
        # 兜底建一条待办继续后续 L2 测试
        r = http("POST", "/im/ai-native/todos/persist", token,
                 {"sessionId": "1_3", "content": f"兜底待办-{tag}"})
        ai_todo_id = (data_of(r).get("todo") or {}).get("id")
        add("C-ai", "fallback todo for chain", ai_todo_id is not None, f"id={ai_todo_id}")
    if ai_todo_id is not None:
        run_l2("im.todo.schedule",
               {"id": ai_todo_id, "startAt": "2026-12-30 14:00:00", "endAt": "2026-12-30 15:00:00"},
               "ImAiTodoChanged", "im.todo.schedule")
        run_l2("im.todo.complete", {"id": ai_todo_id}, "ImAiTodoChanged", "im.todo.complete")
        run_l2("im.todo.remove", {"id": ai_todo_id}, "ImAiTodoChanged", "im.todo.remove")

    run_l2("im.digest.sub.save", {"enabled": True, "runHour": 10}, "ImAiDigestSubChanged", "im.digest.sub.save")
    ai_rule = run_l2("im.takeover.rule.save", {"keyword": f"AI路径急事{tag}", "action": "REMIND", "enabled": True},
                     "ImAiTakeoverRuleChanged", "im.takeover.rule.save")
    ai_rule_id = ((ai_rule.get("result") or {}).get("rule") or {}).get("id")
    entities["aiRuleId"] = ai_rule_id
    add("C-ai", "im.takeover.rule.save row persisted",
        ai_rule_id is not None and db_scalar(conn, "select count(*) from im_ai_takeover_rule where id=%s", (int(ai_rule_id),)) == 1,
        f"id={ai_rule_id}")
    if ai_rule_id is not None:
        run_l2("im.takeover.rule.delete", {"id": ai_rule_id}, "ImAiTakeoverRuleChanged", "im.takeover.rule.delete")
    if ai_faq_id is not None:
        run_l2("im.faq.delete", {"id": ai_faq_id}, "ImAiFaqChanged", "im.faq.delete")

    # C4 参数校验（缺必填/非法枚举/超长/未知动作）
    r = invoke(token, "im.todo.persist", {}, f"im-live-bad-missing-{tag}")
    o = data_of(r)
    add("C-ai", "missing required args rejected (im.todo.persist {})",
        not (ok200(r) and o.get("status") == "SUCCESS"),
        f"http={r['http']} code={r['code']} status={o.get('status')} msg={msg_of(r)[:120]}")
    r = invoke(token, "im.faq.hit", {}, f"im-live-bad-faqhit-{tag}")
    o = data_of(r)
    add("C-ai", "missing required id rejected (im.faq.hit {})",
        not (ok200(r) and o.get("status") == "SUCCESS"),
        f"http={r['http']} code={r['code']} status={o.get('status')} msg={msg_of(r)[:120]}")
    r = invoke(token, "im.takeover.rule.save", {"keyword": "x", "action": "AUTO_REPLY"},
               f"im-live-bad-enum-{tag}")
    o = data_of(r)
    add("C-ai", "illegal enum rejected (takeover action=AUTO_REPLY)",
        not (ok200(r) and o.get("status") == "SUCCESS"),
        f"status={o.get('status')} code={o.get('code')} msg={msg_of(r)[:120]}")
    r = invoke(token, "im.todo.persist", {"sessionId": "1_3", "content": "x" * 1001},
               f"im-live-bad-long-{tag}")
    o = data_of(r)
    long_status = o.get("status")
    add("C-ai", "oversized content rejected (>1000, no pending/side-effect)",
        long_status in ("DENIED", "FAILED") and o.get("code") == "ACTION_INPUT_INVALID" and r["http"] == 422,
        f"http={r['http']} status={long_status} code={o.get('code')} msg={msg_of(r)[:140]}")
    add("C-ai", "oversized content wrote no im_ai_todo row",
        db_scalar(conn, "select count(*) from im_ai_todo where content = %s", ("x" * 1001,)) == 0,
        "no oversized row")
    # 错类型：string 字段传非字符串应被 Schema 拒绝（B-03 入参强校验）
    r = invoke(token, "im.faq.list", {"keyword": 12345}, f"im-live-bad-type-{tag}")
    o = data_of(r)
    add("C-ai", "wrong type rejected (im.faq.list keyword=12345)",
        o.get("status") in ("DENIED", "FAILED") and o.get("code") == "ACTION_INPUT_INVALID" and r["http"] == 422,
        f"http={r['http']} status={o.get('status')} code={o.get('code')} msg={msg_of(r)[:140]}")
    # 非法字符 id（业务串非法）：不得产生业务写入
    idtype_key = f"im-live-bad-idtype-{tag}"
    r = invoke(token, "im.faq.hit", {"id": "abc"}, idtype_key)
    o = data_of(r)
    add("C-ai", "invalid id string rejected (im.faq.hit id='abc')",
        not (ok200(r) and o.get("status") == "SUCCESS") and o.get("code") == "ACTION_INPUT_INVALID" and r["http"] == 422,
        f"http={r['http']} status={o.get('status')} code={o.get('code')} msg={msg_of(r)[:140]}")
    failure_envelope_check("C-ai", "ACTION_INPUT_INVALID failure envelope (HTTP 422 + [CODE] msg + errorCode/traceId/fieldErrors)",
                           r, 422, "ACTION_INPUT_INVALID", request_key=idtype_key)
    unknown_key = f"im-live-bad-unknown-{tag}"
    r = invoke(token, "im.not.exists", {}, unknown_key)
    o = data_of(r)
    add("C-ai", "unknown action rejected with ACTION_NOT_FOUND (not fake success)",
        o.get("status") == "FAILED" and o.get("code") == "ACTION_NOT_FOUND",
        f"http={r['http']} code={r['code']} status={o.get('status')} msg={msg_of(r)[:120]}")
    failure_envelope_check("C-ai", "unknown action -> HTTP 404 + [ACTION_NOT_FOUND] failure envelope",
                           r, 404, "ACTION_NOT_FOUND", request_key=unknown_key)

    # ---------- D. 数据库落库统计 ----------
    ev_rows = []
    cur = conn.cursor()
    cur.execute("select event_type, count(*) from sys_event_outbox "
                "where event_type in ('ImAiTodoChanged','ImAiFaqChanged','ImAiTakeoverRuleChanged',"
                "'ImAiDigestChanged','ImAiDigestSubChanged') group by event_type order by event_type")
    ev_rows = cur.fetchall()
    PARTS["outboxEvents"] = {k: int(v) for k, v in ev_rows}
    for ev in ("ImAiTodoChanged", "ImAiFaqChanged", "ImAiTakeoverRuleChanged", "ImAiDigestChanged", "ImAiDigestSubChanged"):
        n = PARTS["outboxEvents"].get(ev, 0)
        add("D-db", f"outbox has {ev}", n >= 1, f"rows={n}")
    cur.execute("select event_type, payload, correlation_id, created_at from sys_event_outbox "
                "where event_type in ('ImAiTodoChanged','ImAiFaqChanged','ImAiTakeoverRuleChanged',"
                "'ImAiDigestChanged','ImAiDigestSubChanged') order by outbox_id desc limit 3")
    sample_rows = cur.fetchall()
    PARTS["outboxSamples"] = [
        {"event_type": r[0], "payload": str(r[1])[:400], "correlation_id": r[2], "created_at": str(r[3])}
        for r in sample_rows]
    # payload 必须含 envelope 字段
    if sample_rows:
        p0 = sample_rows[0][1]
        payload = p0 if isinstance(p0, dict) else json.loads(str(p0))
        need_keys = ["eventId", "event", "occurredAt", "tenantId", "aggregateId", "correlationId"]
        missing = [k for k in need_keys if k not in payload]
        add("D-db", "outbox payload has event envelope keys", not missing,
            f"missing={missing} keys={sorted(payload.keys())[:12]}")

    cur.execute("select count(*), count(distinct action_code) from sys_action_invocation where action_code like 'im.%%'")
    row = cur.fetchone()
    PARTS["invocations"] = {"count": int(row[0]), "distinctActions": int(row[1])}
    add("D-db", "sys_action_invocation has all 21 im.* actions", int(row[1]) >= 21,
        f"rows={row[0]} distinct={row[1]}")
    cur.execute("select action_code, status, count(*) from sys_action_invocation where action_code like 'im.%%' "
                "group by action_code, status order by action_code limit 60")
    PARTS["invocationBreakdown"] = [{"action": r[0], "status": r[1], "n": int(r[2])} for r in cur.fetchall()]

    cur.execute("select h.state, count(*) from sys_action_hitl h join sys_action_invocation i "
                "on i.invocation_id=h.invocation_id where i.action_code like 'im.%%' group by h.state")
    PARTS["hitlStates"] = {str(r[0]): int(r[1]) for r in cur.fetchall()}
    add("D-db", "sys_action_hitl has approved IM confirmations",
        any(k in ("APPROVED", "APPROVE", "CONFIRMED") for k in PARTS["hitlStates"]) or not PARTS["hitlStates"],
        f"states={PARTS['hitlStates']}")

    cur.execute("select count(*) from im_ai_audit_log")
    audit_n = int(cur.fetchone()[0])
    PARTS["auditRows"] = audit_n
    add("D-db", "im_ai_audit_log non-empty", audit_n >= 1, f"rows={audit_n}")
    cur.execute("select action, count(*) from im_ai_audit_log group by action order by action limit 30")
    PARTS["auditActions"] = {str(r[0]): int(r[1]) for r in cur.fetchall()}

    # ---------- E. 双轨同源一致性 ----------
    def norm(v):
        if isinstance(v, dict):
            return {str(k): norm(x) for k, x in v.items() if k not in ("sourceRefs", "notice", "dataReady", "generatedAt")}
        if isinstance(v, list):
            return [norm(x) for x in v]
        if isinstance(v, bool):
            return v
        if isinstance(v, (int, float)):
            return str(v)
        return v

    r_c = http("GET", "/im/ai-native/faq/list", token)
    r_a = invoke(token, "im.faq.list", {}, f"im-live-parity-faq-{tag}")
    c_d, a_d = data_of(r_c), (data_of(r_a).get("result") or {})
    same = norm(c_d.get("items")) == norm(a_d.get("items")) and norm(c_d.get("count")) == norm(a_d.get("count"))
    add("E-parity", "faq.list classic == AI invoke",
        ok200(r_c) and ok200(r_a) and same, f"classicCount={c_d.get('count')} aiCount={a_d.get('count')}")

    r_c = http("GET", "/im/ai-native/todos/persisted?limit=10", token)
    r_a = invoke(token, "im.todo.list", {"limit": 10}, f"im-live-parity-todo-{tag}")
    c_d, a_d = data_of(r_c), (data_of(r_a).get("result") or {})
    same = norm(c_d.get("items")) == norm(a_d.get("items"))
    add("E-parity", "todo.list classic == AI invoke",
        ok200(r_c) and ok200(r_a) and same, f"classicCount={c_d.get('count')} aiCount={a_d.get('count')}")

    r_c = http("GET", "/im/ai-native/takeover/rules", token)
    r_a = invoke(token, "im.takeover.rule.list", {}, f"im-live-parity-rule-{tag}")
    c_d, a_d = data_of(r_c), (data_of(r_a).get("result") or {})
    same = norm(c_d.get("items")) == norm(a_d.get("items"))
    add("E-parity", "takeover.rule.list classic == AI invoke",
        ok200(r_c) and ok200(r_a) and same, f"classicCount={c_d.get('count')} aiCount={a_d.get('count')}")

    r_c = http("GET", "/im/ai-native/digest/sub", token)
    r_a = invoke(token, "im.digest.sub.get", {}, f"im-live-parity-sub-{tag}")
    c_d, a_d = data_of(r_c), (data_of(r_a).get("result") or {})
    same = norm({k: c_d.get(k) for k in ("success", "enabled", "runHour", "lastRunDate")}) == \
        norm({k: a_d.get(k) for k in ("success", "enabled", "runHour", "lastRunDate")})
    add("E-parity", "digest.sub.get classic == AI invoke",
        ok200(r_c) and ok200(r_a) and same, f"classic={c_d.get('enabled')}/{c_d.get('runHour')} ai={a_d.get('enabled')}/{a_d.get('runHour')}")

    # unread.aggregate 双轨一致 + 「最新消息 / 我未回复」方向核对（验证扫描方向与批量取最新消息修复）
    r_c = http("GET", "/im/ai-native/unread/aggregate?limit=5", token)
    r_a = invoke(token, "im.unread.aggregate", {"limit": 5}, f"im-live-parity-unread-{tag}")
    c_d, a_d = data_of(r_c), (data_of(r_a).get("result") or {})
    same = norm(c_d.get("sessions")) == norm(a_d.get("sessions")) and norm(c_d.get("totals")) == norm(a_d.get("totals"))
    add("E-parity", "unread.aggregate classic == AI invoke",
        ok200(r_c) and ok200(r_a) and same,
        f"classicN={len(c_d.get('sessions') or [])} aiN={len(a_d.get('sessions') or [])}")
    cur = conn.cursor()
    mismatch = []
    checked_rows = 0
    for row in (c_d.get("sessions") or [])[:5]:
        sid = row.get("sessionId")
        cur.execute(
            "select t.from_user_id::text, t.content from ("
            " select distinct on (m.session_id) m.session_id, m.from_user_id, m.content, m.send_time"
            " from im_message m where m.session_id=%s and m.tenant_id='000000' and m.del_flag='0' and m.withdraw_time is null"
            " order by m.session_id, m.send_time desc nulls last, m.id desc) t where not exists ("
            " select 1 from im_session cs where cs.del_flag='0' and cs.clear_time is not null and cs.owner_id='1'"
            " and t.send_time <= cs.clear_time and (cs.group_id = t.session_id"
            " or t.session_id = cs.owner_id || '_' || cs.target_user_id"
            " or t.session_id = cs.target_user_id || '_' || cs.owner_id))", (sid,))
        mr = cur.fetchone()
        if not mr:
            continue
        checked_rows += 1
        from_id, content = mr
        expect_waiting = str(from_id) != "1"
        preview = " ".join((content or "").split()) if content and content.strip() else "[非文本消息]"
        got_msg = " ".join(str(row.get("lastMessage") or "").split())
        if bool(row.get("waitingReply")) != expect_waiting:
            mismatch.append(f"{sid}: waitingReply={row.get('waitingReply')} expect={expect_waiting} from={from_id}")
        elif preview and not got_msg.startswith(preview[:20].rstrip("…")):
            mismatch.append(f"{sid}: lastMessage={got_msg[:30]} expect={preview[:30]}")
    add("E-parity", "unread.aggregate rows match latest non-withdrawn message in DB",
        not mismatch, f"checked={checked_rows} mismatches={mismatch[:3]}")

    # ---------- F. 时延测量 ----------
    # 基线：同类只读接口（不经 Action Mesh 网关的会话列表），用于区分机器负载与接口自身耗时
    baseline_samples = []
    for _ in range(10):
        rb = http("GET", "/fe/im/session/list", token, None, throttle=False)
        if rb["http"] == 200:
            baseline_samples.append(rb["ms"])
    if baseline_samples:
        bs = sorted(baseline_samples)
        PARTS["perfBaseline"] = {
            "endpoint": "GET /fe/im/session/list", "n": len(bs),
            "p50": bs[len(bs) // 2], "p95": bs[min(len(bs) - 1, int(round(len(bs) * 0.95)) - 1)],
            "max": bs[-1],
        }
    # F2 经典 REST 4 个主要读端点（不经 /action/invoke 的经典入口基线）
    perf_targets = [
        ("GET /im/ai-native/faq/list", "GET", "/im/ai-native/faq/list", None),
        ("GET /im/ai-native/todos/persisted", "GET", "/im/ai-native/todos/persisted?limit=10", None),
        ("GET /im/ai-native/unread/aggregate", "GET", "/im/ai-native/unread/aggregate?limit=5", None),
        ("GET /im/ai-native/digest/sub", "GET", "/im/ai-native/digest/sub", None),
    ]
    # 平台 L2 单用户配额（UserQuotaInterceptor，Tier0 = 20 req/s、突发 20）会在不间隔的连发下
    # 返回 HTTP 429 + Retry-After: 1：这是预期的过载保护，不是接口缺陷。压测口径：
    # 429 不计入时延样本，按 Retry-After 等待后重试；必须采满 20 个 200 样本，并如实记录重试次数。
    classic_perf = {}
    classic_quota_retries = {}
    for label, method, path, body in perf_targets:
        samples = []
        quota_retries = 0
        err = None
        attempts = 0
        while len(samples) < 20 and attempts < 40:
            rr = http(method, path, token, body, throttle=False)
            attempts += 1
            if rr["http"] == 429:
                quota_retries += 1
                time.sleep(1.05)
                continue
            if rr["http"] != 200:
                err = f"http={rr['http']} code={rr['code']} msg={msg_of(rr)[:120]}"
                break
            samples.append(rr["ms"])
        classic_quota_retries[label] = quota_retries
        samples_sorted = sorted(samples)
        if err is None and len(samples_sorted) == 20:
            n = len(samples_sorted)
            p50 = samples_sorted[int(n * 0.50) - 1 if n >= 2 else 0]
            p95 = samples_sorted[max(0, int(round(n * 0.95)) - 1)]
            classic_perf[label] = {"n": n, "p50": p50, "p95": p95, "max": samples_sorted[-1],
                                   "quotaRetries": quota_retries}
            add("F-perf", f"{label} p95<=500ms", p95 <= 500,
                f"n={n} p50={p50}ms p95={p95}ms max={samples_sorted[-1]}ms quota429Retries={quota_retries}")
        elif err is None:
            classic_perf[label] = {"n": len(samples_sorted), "quotaRetries": quota_retries,
                                   "error": "insufficient samples after quota retries"}
            add("F-perf", f"{label} measured n=20", False,
                f"n={len(samples_sorted)} quota429Retries={quota_retries}")
        else:
            classic_perf[label] = {"n": len(samples_sorted), "quotaRetries": quota_retries, "error": err}
            add("F-perf", f"{label} measured", False, err)
    PARTS["perfQuotaRetries"] = {"classic": classic_quota_retries}

    # F3 21 条 IM Action 经 /action/invoke 逐一压测（每动作 n=20，顺序请求）：
    # - QUERY/DRAFT 真实调用（写操作走 dryRun=true 无副作用，返回 DRY_RUN）；
    # - 预算取各自 manifest slo：p95<=p95_ms、p99<=p99_ms；
    # - im.faq.draft 已异步化：冷启动首次触发后台生成返回 pending，后续请求命中在途/缓存，单次调用耗时受有界等待约束。
    perf_action_targets = [
        ("im.unread.aggregate", {"limit": 5}, False),
        ("im.todo.list", {"limit": 10}, False),
        ("im.digest.generate", {"useModel": False, "limit": 5}, False),
        ("im.digest.sub.get", {}, False),
        ("im.digest.history", {"limit": 5}, False),
        ("im.takeover.rule.list", {}, False),
        ("im.ai.audit.list", {"limit": 5}, False),
        ("im.faq.list", {}, False),
        ("im.reply.recommend", {"sessionId": "1_3", "sessionType": "group", "query": "报销", "limit": 3}, False),
        ("im.faq.draft", {"question": f"性能压测FAQ-{tag}-差旅报销需要哪些材料", "context": "财务制度"}, False),
        ("im.faq.hit", {"id": 1}, True),
        ("im.digest.check", {}, True),
        ("im.todo.persist", {"sessionId": "1_3", "sessionType": "group", "sessionName": "压测群", "content": "性能压测待办"}, True),
        ("im.todo.complete", {"id": 1}, True),
        ("im.todo.remove", {"id": 1}, True),
        ("im.todo.schedule", {"id": 1, "startAt": "2026-12-29 09:00:00", "endAt": "2026-12-29 10:00:00"}, True),
        ("im.digest.sub.save", {"enabled": True, "runHour": 9}, True),
        ("im.takeover.rule.save", {"keyword": "性能压测规则", "action": "REMIND", "enabled": True}, True),
        ("im.takeover.rule.delete", {"id": 1}, True),
        ("im.faq.save", {"question": "性能压测FAQ问题", "answer": "性能压测FAQ答案"}, True),
        ("im.faq.delete", {"id": 1}, True),
    ]
    action_perf = {}
    action_quota_retries = {}
    for action, args, dry_flag in perf_action_targets:
        samples = []
        err = None
        quota_retries = 0
        attempts = 0
        while len(samples) < 20 and attempts < 40:
            rr = invoke(token, action, args, f"im-perf-{tag}-{action}-{attempts}", dry_run=dry_flag)
            attempts += 1
            if rr["http"] == 429:
                quota_retries += 1
                time.sleep(1.05)
                continue
            if rr["http"] != 200 or rr["code"] != 200:
                err = f"http={rr['http']} code={rr['code']} msg={msg_of(rr)[:120]}"
                break
            out = data_of(rr)
            status = out.get("status")
            expect_status = "DRY_RUN" if dry_flag else "SUCCESS"
            if status != expect_status:
                err = f"status={status} expect={expect_status} msg={msg_of(rr)[:120]}"
                break
            samples.append(rr["ms"])
        action_quota_retries[action] = quota_retries
        if err or len(samples) != 20:
            action_perf[action] = {"n": len(samples), "quotaRetries": quota_retries,
                                   "error": err or "insufficient samples after quota retries"}
            add("F-perf", f"action {action} measured (n=20)", False,
                err or f"n={len(samples)} quota429Retries={quota_retries}")
            continue
        ss = sorted(samples)
        n = len(ss)
        p50 = ss[int(n * 0.50) - 1 if n >= 2 else 0]
        p95 = ss[max(0, int(round(n * 0.95)) - 1)]
        p99 = ss[max(0, int(round(n * 0.99)) - 1)]
        slo = load_action_slo(action)
        p95_budget = int(slo.get("p95_ms") or 500)
        p99_budget = int(slo.get("p99_ms") or 1500)
        action_perf[action] = {"n": n, "p50": p50, "p95": p95, "p99": p99, "max": ss[-1],
                               "p95Budget": p95_budget, "p99Budget": p99_budget, "dryRun": dry_flag,
                               "quotaRetries": quota_retries}
        add("F-perf", f"action {action} p95<={p95_budget}ms & p99<={p99_budget}ms",
            p95 <= p95_budget and p99 <= p99_budget,
            f"n={n} p50={p50}ms p95={p95}ms p99={p99}ms max={ss[-1]}ms dryRun={dry_flag} quota429Retries={quota_retries}")
    PARTS["perfQuotaRetries"] = {"classic": classic_quota_retries, "actions": action_quota_retries}
    add("F-perf", "21 IM actions covered by per-action latency measurement",
        len(action_perf) == 21, f"measured={len(action_perf)}/21")
    PARTS["perf"] = {"classic": classic_perf, "actions": action_perf}

    # 清理验收临时账号/角色
    try:
        cur = conn.cursor()
        for uid in probe_cleanup["users"]:
            cur.execute("delete from sys_user_role where user_id=%s", (uid,))
            cur.execute("delete from sys_user where user_id=%s", (uid,))
        for rid in probe_cleanup["roles"]:
            cur.execute("delete from sys_user_role where role_id=%s", (rid,))
            cur.execute("delete from sys_role where role_id=%s", (rid,))
        PARTS["probeCleanup"] = "done"
    except Exception as ex:  # noqa: BLE001
        PARTS["probeCleanup"] = f"error: {ex}"

    # ---------- 汇总 ----------
    failed = [c for c in CHECKS if not c["ok"]]
    report.update({
        "finishedAt": time.strftime("%Y-%m-%dT%H:%M:%S"),
        "total": len(CHECKS),
        "passed": len(CHECKS) - len(failed),
        "failed": len(failed),
        "checks": CHECKS,
        "failedChecks": failed,
        "parts": PARTS,
    })
    OUT_JSON.write_text(json.dumps(report, ensure_ascii=False, indent=2, default=str), encoding="utf-8")
    print(f"\nSUMMARY total={len(CHECKS)} passed={len(CHECKS) - len(failed)} failed={len(failed)} report={OUT_JSON}")
    for c in failed:
        print("FAILED: " + c["group"] + "/" + c["name"] + " :: " + c["detail"])
    conn.close()
    return 0 if not failed else 1


if __name__ == "__main__":
    sys.exit(main())
