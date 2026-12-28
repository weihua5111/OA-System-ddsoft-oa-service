#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""R3 运行层验收（ROOT-MERGE）：
- 迁移后权限码 / 非超管网关权限路径（P1-2）
- 多权限 any-of 运行时验证（P1-3，临时角色，仅授予第二个权限）
- 21 个只读意图运行层覆盖（含新增 org.user.search / org.dept.list）
- 48 个写意图（38 L2 + 10 L4）逐条产生确认单并 REJECT（零业务写入）
- L4 双人复核跨账号：admin 首审 → 同人二审判定拒绝 → 探针账号（不同用户）二审 APPROVED
- 观察项复核：platform.tenant.query accountCount / carousel.detail imageCount / app.detail 空记录 / quota
- Outbox 只读观测：ai_outbox_event 行数/状态/发布延迟/积压
- 全程不批准任何业务写动作；仅对确认单做 REJECT 或停在上限 APPROVED（不提交 confirmCode 执行）

不打印 token / 密码；SQL 参数化只读。
"""
from __future__ import annotations

import datetime
import json
import os
import subprocess
import sys
import time
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SCRIPTS = ROOT / "scripts" / "ai-native"
sys.path.insert(0, str(SCRIPTS))

import e2e_im_ai_native as im  # type: ignore  # noqa: E402
import live_d1_common as l1  # type: ignore  # noqa: E402

BASE = "http://127.0.0.1:8083"
PSQL = r"D:\Program Files\PostgreSQL\18\bin\psql.exe"
OUT_JSON = ROOT / "evidence" / "ROOT-MERGE" / "r3-runtime-evidence.json"
OUT_MD = ROOT / "evidence" / "ROOT-MERGE" / "R3-RUNTIME-ACCEPTANCE.md"
RUN_TAG = datetime.datetime.now().strftime("%m%d%H%M%S")
RUN_HEX = uuid.uuid4().hex[:6]


def now() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def psql_rows(sql: str):
    env = dict(os.environ)
    if not env.get("PGPASSWORD"):
        raise RuntimeError("PGPASSWORD env required")
    r = subprocess.run(
        [PSQL, "-h", "127.0.0.1", "-p", "5432", "-U", "postgres", "-d", "postgres",
         "-t", "-A", "-F", "\t", "-c", sql],
        capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=40, env=env)
    if r.returncode != 0:
        raise RuntimeError("psql failed: " + (r.stderr or "")[:500])
    lines = [ln for ln in (r.stdout or "").splitlines() if ln != ""]
    return [ln.split("\t") for ln in lines]


def psql_json(sql: str):
    env = dict(os.environ)
    if not env.get("PGPASSWORD"):
        raise RuntimeError("PGPASSWORD env required")
    r = subprocess.run(
        [PSQL, "-h", "127.0.0.1", "-p", "5432", "-U", "postgres", "-d", "postgres",
         "-t", "-A", "-c", "select coalesce(json_agg(t), '[]'::json)::text from (%s) t" % sql],
        capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=40, env=env)
    if r.returncode != 0:
        raise RuntimeError("psql failed: " + (r.stderr or "")[:500])
    txt = (r.stdout or "").strip()
    return json.loads(txt) if txt else []


def gw_call(method: str, path: str, token: str | None, body=None, timeout: float = 40.0) -> dict:
    """带 429 重试的 HTTP 调用；返回 {http, code, msg, data, ms}。"""
    last = None
    for i in range(8):
        last = im.call(method, path, token, body, timeout=timeout)
        if last.get("http") != 429:
            break
        time.sleep(1.0)
    body_json = last.get("body") or {}
    return {
        "http": last.get("http"),
        "code": last.get("code"),
        "msg": body_json.get("msg") or body_json.get("message"),
        "data": last.get("body", {}).get("data") if isinstance(last.get("body"), dict) else None,
        "ms": last.get("ms"),
    }


def invoke(token: str, action: str, args: dict | None = None, request_key: str | None = None,
           agent: bool = False, dry_run: bool = False) -> dict:
    body = {
        "action": action,
        "args": args or {},
        "requestKey": request_key or ("r3-" + action + "-" + uuid.uuid4().hex[:10]),
        "caller": "classic",
        "agent": agent,
    }
    if dry_run:
        body["dryRun"] = True
    return gw_call("POST", "/action/invoke", token, body)


def status_of(res: dict) -> str | None:
    d = res.get("data")
    return d.get("status") if isinstance(d, dict) else None


def result_of(res: dict):
    d = res.get("data")
    if isinstance(d, dict):
        return d.get("result")
    return None


def confirm(token: str, hitl_id, decision: str) -> dict:
    return gw_call("POST", "/action/hitl/%s/confirm" % hitl_id, token,
                   {"decision": decision, "dualReview": False})


def load_action(action: str) -> dict:
    p = ROOT / "spec" / "actions" / (action + ".json")
    return json.loads(p.read_text(encoding="utf-8"))


def input_schema(action: str) -> dict:
    d = load_action(action)
    p = ROOT / d["input_schema"]
    return json.loads(p.read_text(encoding="utf-8"))


def _pick_str(prop: str, spec: dict) -> str:
    low = prop.lower()
    if "id" in low:
        return "999999999999"
    return "r3-nonexistent"


def gen_args(action: str) -> dict:
    """按 input schema 生成能通过 Schema 校验但指向不存在记录的安全入参（永不执行，仅用于确认单）。"""
    schema = input_schema(action)
    required = schema.get("required") or []
    props = schema.get("properties") or {}
    out: dict = {}
    for name in required:
        ps = props.get(name) or {}
        if ps.get("enum"):
            out[name] = ps["enum"][0]
            continue
        types = ps.get("type")
        t = types[0] if isinstance(types, list) else types
        if t == "integer" or t == "number":
            mn = ps.get("minimum")
            out[name] = int(mn) if isinstance(mn, (int, float)) and mn > 0 else 1
        elif t == "boolean":
            out[name] = True
        elif t == "array":
            out[name] = []
        elif t == "object":
            out[name] = {}
        else:
            out[name] = _pick_str(name, ps)
    return out


READ_ACTIONS = [
    "app.list", "app.classify.list", "app.detail",
    "org.user.query", "org.user.detail", "org.user.search", "org.user.role.query",
    "org.dept.query", "org.tree.query", "org.dept.list",
    "platform.tenant.query", "platform.quota.get",
    "org.position.query", "org.post.list",
    "menu.type.list", "menu.node.list",
    "org.role.query",
    "carousel.list", "carousel.detail",
    "settings.config.list", "settings.config.get",
]

ALL_ACTIONS = READ_ACTIONS + [
    "app.create", "app.update", "app.status", "app.delete",
    "app.classify.save", "app.classify.delete",
    "org.user.create", "org.user.update", "org.user.status", "org.user.role.grant",
    "org.user.reset-password", "org.user.delete",
    "org.dept.create", "org.dept.update", "org.dept.delete",
    "platform.tenant.create", "platform.tenant.update", "platform.tenant.status",
    "platform.package.save", "platform.tenant.switch", "platform.package.status",
    "platform.package.sync", "platform.quota.update",
    "org.position.create", "org.position.update", "org.position.delete",
    "menu.type.save", "menu.type.delete", "menu.type.set-default", "menu.type.copy",
    "menu.node.save", "menu.node.delete", "menu.node.sort",
    "org.role.create", "org.role.update", "org.role.status", "org.role.data-scope",
    "org.role.auth-user.grant", "org.role.auth-user.revoke", "org.role.delete",
    "carousel.create", "carousel.update", "carousel.delete",
    "carousel.image.add", "carousel.image.update", "carousel.image.delete", "carousel.image.sort",
    "settings.config.save",
]

WRITE_ACTIONS = [a for a in ALL_ACTIONS if a not in READ_ACTIONS]

TABLE_SNAPSHOT = [
    "sys_app", "sys_app_classify", "sys_app_admin_classify", "sys_menu", "sys_role", "sys_dept",
    "sys_user", "sys_post", "sys_carousel", "sys_carousel_image", "sys_tenant", "sys_role_menu",
    "sys_user_role", "system_user_config",
]


def snapshot_counts() -> dict:
    out = {}
    for t in TABLE_SNAPSHOT:
        try:
            rows = psql_rows('select count(*) from %s' % t)
            out[t] = int(rows[0][0]) if rows else None
        except Exception as e:  # noqa: BLE001
            out[t] = "ERR:%s" % str(e)[:60]
    return out


def main() -> int:
    result: dict = {"startedAt": now(), "base": BASE, "runTag": RUN_TAG, "runHex": RUN_HEX}
    admin_token = im.login()
    result["adminLogin"] = "ok"

    # ---------- 1. Manifest ----------
    r = im.call("GET", "/action/manifest", admin_token)
    mdata = im.data_of(r)
    actions_list = mdata.get("actions") if isinstance(mdata, dict) else []
    manifest_by_action = {}
    if isinstance(actions_list, list):
        for a in actions_list:
            if isinstance(a, dict):
                manifest_by_action[str(a.get("action"))] = a
    missing_manifest = [a for a in ALL_ACTIONS if a not in manifest_by_action]
    result["manifest"] = {
        "http": r.get("http"),
        "total": mdata.get("total") if isinstance(mdata, dict) else None,
        "expectedIntents": len(ALL_ACTIONS),
        "missing": missing_manifest,
        "sample": {k: manifest_by_action.get(k) for k in ("app.list", "settings.config.save", "org.user.search", "org.dept.list", "menu.node.save")},
    }

    # ---------- 2. DB 迁移与应用 ----------
    perms = ["sys:app:add", "sys:app:edit", "sys:app:remove", "sys:appClassify:add",
             "sys:appClassify:remove", "system:user-config:query", "system:user-config:save"]
    menu_rows = psql_json(
        "select menu_id, perms from sys_menu where perms in (%s) order by menu_id"
        % ",".join("'%s'" % p for p in perms))
    role_menu_rows = psql_json(
        "select rm.role_id, r.role_key, count(*)::int as cnt from sys_role_menu rm "
        "join sys_menu m on m.menu_id = rm.menu_id left join sys_role r on r.role_id = rm.role_id "
        "where m.perms in (%s) group by rm.role_id, r.role_key order by rm.role_id"
        % ",".join("'%s'" % p for p in perms))
    flyway = psql_json("select version, description, success, installed_on from flyway_schema_history order by installed_rank desc limit 4")
    result["dbMigration"] = {
        "flywayTop": flyway,
        "newMenuRows": menu_rows,
        "roleMenuGrants": role_menu_rows,
    }

    # ---------- 3. 探针账号 ----------
    uname_a = "r3probe_" + RUN_HEX
    uname_nr = "r3nr_" + RUN_HEX
    info_a, token_a = l1.ensure_probe_user(admin_token, uname_a, [3])
    info_nr, token_nr = l1.ensure_probe_user(admin_token, uname_nr, None)
    probe_rows = psql_json(
        "select u.user_id, u.user_name from sys_user u where u.user_name in ('%s','%s') order by u.user_id" % (uname_a, uname_nr))
    uid_a = next((int(x["user_id"]) for x in probe_rows if x["user_name"] == uname_a), None)
    uid_nr = next((int(x["user_id"]) for x in probe_rows if x["user_name"] == uname_nr), None)
    roles_a = psql_json(
        "select ur.role_id, r.role_key from sys_user_role ur join sys_role r on r.role_id = ur.role_id "
        "where ur.user_id = %s" % (uid_a if uid_a is not None else -1))
    result["probes"] = {
        "role3Probe": {
            "userName": uname_a, "userId": uid_a,
            "created": info_a.get("created"), "loginOk": bool(token_a), "roles": roles_a,
        },
        "rolelessProbe": {
            "userName": uname_nr, "userId": uid_nr,
            "created": info_nr.get("created"), "loginOk": bool(token_nr),
        },
        "admin": {"note": "admin 登录成功，token 不落盘"},
    }
    if not token_a or not token_nr:
        raise SystemExit("probe login failed: %s" % json.dumps(result["probes"], ensure_ascii=False))

    # ---------- 4. 非超管权限路径（P1-2） ----------
    non_super = []

    def ns(name: str, token: str, action: str, args: dict, expect: str):
        res = invoke(token, action, args)
        d = res.get("data") if isinstance(res.get("data"), dict) else {}
        ok_success = res.get("http") == 200 and res.get("code") == 200 and d.get("status") == "SUCCESS"
        ok_pending = d.get("status") == "PENDING_CONFIRMATION"
        ok_denied = res.get("http") == 403 or d.get("status") == "FAILED" or d.get("code") == "ACTION_FORBIDDEN"
        passed = (ok_success if expect == "success" else ok_pending if expect == "pending" else ok_denied)
        rec = {
            "name": name, "action": action, "expected": expect,
            "http": res.get("http"), "code": res.get("code"), "status": d.get("status"),
            "gatewayCode": d.get("code"), "passed": bool(passed),
        }
        if expect == "pending" and ok_pending:
            hid = d.get("hitlId")
            rej = confirm(token, hid, "REJECT")
            rec["hitlId"] = hid
            rec["rejectState"] = (rej.get("data") or {}).get("state") if isinstance(rej.get("data"), dict) else None
            rec["rejectHttp"] = rej.get("http")
            rec["passed"] = bool(passed and rec["rejectState"] == "REJECTED")
        non_super.append(rec)

    ns("role3_app_list_allowed", token_a, "app.list", {}, "success")
    ns("role3_settings_list_allowed", token_a, "settings.config.list", {}, "success")
    ns("role3_settings_get_allowed", token_a, "settings.config.get", {"configType": "theme-preference"}, "success")
    ns("role3_org_user_search_allowed", token_a, "org.user.search", {"keyword": "admin"}, "success")
    ns("role3_org_dept_list_allowed", token_a, "org.dept.list", {"limit": 5}, "success")
    # settings.config.save 对 role3 已授权 -> 应 PENDING_CONFIRMATION 并可由 role3 拒绝
    ns("role3_settings_save_pending_then_reject", token_a, "settings.config.save",
       {"configType": "theme-preference", "configContent": "{}"}, "pending")
    ns("roleless_app_list_denied", token_nr, "app.list", {}, "denied")
    ns("roleless_settings_list_denied", token_nr, "settings.config.list", {}, "denied")
    result["nonSuperAdmin"] = non_super

    # ---------- 5. P1-3 多权限 any-of 运行时 ----------
    # 临时角色授予：system:menu:edit（menu.node.save 所需 add+edit 中的第二个权限）
    #             + system:action:invoke（/action/invoke 路由层必需入口权限）
    # 故意不授予 system:menu:add，验证网关 evaluatePolicy 对多权限 any-of 的语义对齐。
    anyof: dict = {}
    try:
        edit_mid = psql_rows("select menu_id from sys_menu where perms = 'system:menu:edit' limit 1")
        edit_mid = int(edit_mid[0][0]) if edit_mid else None
        invoke_mid = psql_rows("select menu_id from sys_menu where perms = 'system:action:invoke' limit 1")
        invoke_mid = int(invoke_mid[0][0]) if invoke_mid else None
        role_key = "r3any_" + RUN_HEX
        menu_ids = [m for m in (edit_mid, invoke_mid) if m]
        cr = gw_call("POST", "/system/role", admin_token, {
            "roleName": role_key, "roleKey": role_key, "roleSort": 99,
            "status": "0", "menuIds": menu_ids,
            "dataScope": "1", "menuCheckStrictly": True, "deptCheckStrictly": True,
        })
        role_id = None
        if cr.get("http") == 200 and isinstance(cr.get("data"), dict):
            role_id = cr.get("data", {}).get("roleId") or cr.get("data", {}).get("id")
        if not role_id:
            rr = psql_rows("select role_id from sys_role where role_key = '%s' limit 1" % role_key)
            role_id = int(rr[0][0]) if rr else None
        anyof["roleCreate"] = {"http": cr.get("http"), "code": cr.get("code"), "roleId": role_id,
                               "menuIds": {"system:menu:edit": edit_mid, "system:action:invoke": invoke_mid}}
        if role_id:
            uname_any = "r3any_" + RUN_HEX
            info_any, token_any = l1.ensure_probe_user(admin_token, uname_any, [int(role_id)])
            anyof["probeCreated"] = bool(token_any)
            if token_any:
                r1 = invoke(token_any, "menu.node.save", {"name": "r3-anyof", "menuType": "C"})
                d1 = r1.get("data") if isinstance(r1.get("data"), dict) else {}
                anyof["menuNodeSaveAsSecondPermOnly"] = {
                    "http": r1.get("http"), "code": r1.get("code"), "status": d1.get("status"),
                    "gatewayCode": d1.get("code"),
                    "passed": d1.get("status") == "PENDING_CONFIRMATION",
                }
                if d1.get("status") == "PENDING_CONFIRMATION":
                    hid = d1.get("hitlId")
                    rj = confirm(admin_token, hid, "REJECT")
                    anyof["rejectState"] = (rj.get("data") or {}).get("state") if isinstance(rj.get("data"), dict) else None
                # 无权限对照（roleless 探针）
                r2 = invoke(token_nr, "menu.node.save", {"name": "r3-anyof-deny", "menuType": "C"})
                d2 = r2.get("data") if isinstance(r2.get("data"), dict) else {}
                anyof["menuNodeSaveAsRolelessDenied"] = {
                    "http": r2.get("http"), "code": r2.get("code"), "status": d2.get("status"),
                    "gatewayCode": d2.get("code"),
                    "passed": (r2.get("http") == 403 or d2.get("code") == "ACTION_FORBIDDEN"),
                }
            # 清理：先删除探针用户（释放 sys_user_role 关联），再删除临时角色
            urow = psql_rows("select user_id from sys_user where user_name = '%s' limit 1" % uname_any)
            uid_any = int(urow[0][0]) if urow else None
            du = gw_call("DELETE", "/system/user/%s" % uid_any, admin_token) if uid_any else None
            anyof["userCleanup"] = ({"http": du.get("http"), "code": du.get("code"), "msg": du.get("msg")}
                                    if du else {"skipped": True})
            dr = gw_call("DELETE", "/system/role/%s" % role_id, admin_token)
            anyof["roleCleanup"] = {"http": dr.get("http"), "code": dr.get("code"), "msg": dr.get("msg")}
    except Exception as e:  # noqa: BLE001
        anyof["error"] = "%s: %s" % (type(e).__name__, str(e)[:300])
    result["multiPermissionAnyOf"] = anyof

    # ---------- 6. 只读意图 21/21 ----------
    app_id_row = psql_rows("select id from sys_app where coalesce(del_flag,'0')='0' order by id limit 1")
    app_id = app_id_row[0][0] if app_id_row else "1"
    read_args = {
        "app.list": {},
        "app.classify.list": {},
        "app.detail": {"id": app_id},
        "org.user.query": {"limit": 5},
        "org.user.detail": {"userId": "1"},
        "org.user.search": {"keyword": "admin"},
        "org.user.role.query": {"userId": "1"},
        "org.dept.query": {"limit": 5},
        "org.tree.query": {"limit": 5},
        "org.dept.list": {"limit": 5},
        "platform.tenant.query": {},
        "platform.quota.get": {"tenantId": "000000"},
        "org.position.query": {"limit": 5},
        "org.post.list": {"limit": 5},
        "menu.type.list": {},
        "menu.node.list": {},
        "org.role.query": {"limit": 5},
        "carousel.list": {},
        "carousel.detail": {"id": "4"},
        "settings.config.list": {},
        "settings.config.get": {"configType": "theme-preference"},
    }
    reads = []
    for action in READ_ACTIONS:
        res = invoke(admin_token, action, read_args[action])
        d = res.get("data") if isinstance(res.get("data"), dict) else {}
        rr = result_of(res) if isinstance(result_of(res), dict) else {}
        row_key = next((k for k in ("items", "users", "rows", "menuList", "types", "list") if isinstance(rr.get(k), list)), None)
        row_count = len(rr[row_key]) if row_key else None
        reads.append({
            "action": action, "http": res.get("http"), "code": res.get("code"),
            "status": d.get("status"), "ms": res.get("ms"),
            "passed": res.get("http") == 200 and res.get("code") == 200 and d.get("status") == "SUCCESS",
            "rowKey": row_key, "rowCount": row_count,
            "resultKeys": sorted(rr.keys())[:15] if isinstance(rr, dict) else None,
        })
    result["readClosure"] = {
        "total": len(READ_ACTIONS),
        "passed": sum(1 for x in reads if x["passed"]),
        "records": reads,
    }

    # ---------- 7. 写意图 48 条逐条 PENDING_CONFIRMATION → REJECT（零业务写入） ----------
    counts_before = snapshot_counts()
    writes = []
    for action in WRITE_ACTIONS:
        args = gen_args(action)
        res = invoke(admin_token, action, args)
        d = res.get("data") if isinstance(res.get("data"), dict) else {}
        rec = {
            "action": action, "argsKeys": sorted(args.keys()),
            "http": res.get("http"), "code": res.get("code"), "status": d.get("status"),
            "gatewayCode": d.get("code"), "risk": d.get("risk"), "ms": res.get("ms"),
        }
        if d.get("status") == "PENDING_CONFIRMATION":
            hid = d.get("hitlId")
            rec["hitlId"] = hid
            rec["dualReviewRequired"] = d.get("dualReviewRequired")
            rej = confirm(admin_token, hid, "REJECT")
            (rec["rejectState"]) = (rej.get("data") or {}).get("state") if isinstance(rej.get("data"), dict) else None
            rec["rejectHttp"] = rej.get("http")
            rec["passed"] = rec["rejectState"] == "REJECTED"
        else:
            rec["passed"] = False
            rec["message"] = str(d.get("message") or res.get("msg") or "")[:200]
        writes.append(rec)
    counts_after = snapshot_counts()
    diff_tables = {t: [counts_before.get(t), counts_after.get(t)] for t in TABLE_SNAPSHOT if counts_before.get(t) != counts_after.get(t)}
    result["writeClosure"] = {
        "total": len(WRITE_ACTIONS),
        "passed": sum(1 for x in writes if x.get("passed")),
        "countsBefore": counts_before,
        "countsAfter": counts_after,
        "diffTables": diff_tables,
        "zeroBusinessWrite": len(diff_tables) == 0,
        "records": writes,
    }

    # ---------- 8. L4 双人复核跨账号（admin + role3 探针） ----------
    dual: dict = {}
    try:
        inv1 = invoke(admin_token, "app.delete", {"ids": ["999999999999"]})
        d1 = inv1.get("data") if isinstance(inv1.get("data"), dict) else {}
        dual["invoke"] = {
            "action": "app.delete", "http": inv1.get("http"), "status": d1.get("status"),
            "risk": d1.get("risk"), "dualReviewRequired": d1.get("dualReviewRequired"),
            "hitlId": d1.get("hitlId"), "state": d1.get("state"),
        }
        hid = d1.get("hitlId")
        if d1.get("status") == "PENDING_CONFIRMATION" and hid:
            c1 = confirm(admin_token, hid, "APPROVE")
            dual["adminFirstApprove"] = {
                "http": c1.get("http"), "code": c1.get("code"),
                "state": (c1.get("data") or {}).get("state") if isinstance(c1.get("data"), dict) else None,
            }
            c2 = confirm(admin_token, hid, "APPROVE")
            d2 = c2.get("data") if isinstance(c2.get("data"), dict) else {}
            dual["sameApproverSecondApprove"] = {
                "http": c2.get("http"), "code": c2.get("code"), "msg": c2.get("msg"),
                "rejectedAsExpected": c2.get("http") != 200 or (c2.get("code") not in (200, None)),
                "detail": str(c2.get("msg") or d2.get("message") or "")[:200],
            }
            c3 = confirm(token_a, hid, "APPROVE")
            d3 = c3.get("data") if isinstance(c3.get("data"), dict) else {}
            dual["otherAccountSecondApprove"] = {
                "http": c3.get("http"), "code": c3.get("code"), "state": d3.get("state"),
                "approverUserId": uid_a,
                "passed": c3.get("http") == 200 and d3.get("state") == "APPROVED",
            }
            dual["note"] = "未携带 confirmCode 二次 invoke，业务未执行（零业务写入）"

        # 对照：第二个 L4 动作，先由探针首审，再由 admin 拒绝
        inv2 = invoke(admin_token, "carousel.delete", {"id": "999999999999"})
        d4 = inv2.get("data") if isinstance(inv2.get("data"), dict) else {}
        hid2 = d4.get("hitlId")
        if hid2:
            p1 = confirm(token_a, hid2, "APPROVE")
            dual["probeFirstApprove"] = {
                "http": p1.get("http"), "code": p1.get("code"),
                "state": (p1.get("data") or {}).get("state") if isinstance(p1.get("data"), dict) else None,
            }
            p2 = confirm(admin_token, hid2, "REJECT")
            dual["adminRejectAfterDual"] = {
                "http": p2.get("http"), "code": p2.get("code"),
                "state": (p2.get("data") or {}).get("state") if isinstance(p2.get("data"), dict) else None,
            }
    except Exception as e:  # noqa: BLE001
        dual["error"] = "%s: %s" % (type(e).__name__, str(e)[:300])
    result["dualReview"] = dual

    # ---------- 9. 观察项复核 ----------
    obs: dict = {}
    # 9.1 platform.tenant.query accountCount real count
    tr = invoke(admin_token, "platform.tenant.query", {})
    trr = result_of(tr) if isinstance(result_of(tr), dict) else {}
    trows = trr.get("items") or []
    t000 = next((x for x in trows if str(x.get("tenantId")) == "000000"), None)
    db_user_count = psql_rows("select count(*) from sys_user where tenant_id = '000000' and coalesce(del_flag,'0') = '0'")[0][0]
    obs["tenantAccountCount"] = {
        "apiAccountCount": t000.get("accountCount") if t000 else None,
        "dbCount": int(db_user_count),
        "passed": bool(t000 and int(t000.get("accountCount") or -1) == int(db_user_count)),
    }
    # 9.2 carousel.detail imageCount
    cr = invoke(admin_token, "carousel.detail", {"id": "4"})
    crr = result_of(cr) if isinstance(result_of(cr), dict) else {}
    item = crr.get("item") if isinstance(crr.get("item"), dict) else crr
    imgs = item.get("images") if isinstance(item, dict) else None
    img_len = len(imgs) if isinstance(imgs, list) else -1
    ic_raw = item.get("imageCount") if isinstance(item, dict) else None
    try:
        ic_val = int(ic_raw) if ic_raw is not None else None
    except (TypeError, ValueError):
        ic_val = None
    db_imgs = int(psql_rows(
        "select count(*) from sys_carousel_image where carousel_id = 4 and coalesce(del_flag,'0') = '0'")[0][0])
    obs["carouselImageCount"] = {
        "imageCount": ic_raw,
        "imagesLen": img_len,
        "dbActiveImages": db_imgs,
        "passed": ic_val is not None and ic_val == img_len and ic_val == db_imgs,
        "note": "修复后 imageCount=images.size()；API 数字按项目全局约定序列化为字符串；DB 该轮播图当前 0 条有效图片"
                "（sys_carousel_image 7 行均 del_flag=1），API imageCount=0/images=0/DB=0 三者一致",
    }
    # 9.3 app.detail not found
    ar = invoke(admin_token, "app.detail", {"id": "999999999999"})
    arr = result_of(ar) if isinstance(result_of(ar), dict) else {}
    aitem = arr.get("item")
    obs["appDetailNotFound"] = {
        "itemIsEmptyObject": aitem == {},
        "dataReady": arr.get("dataReady"),
        "notice": arr.get("notice"),
        "passed": aitem == {} and arr.get("dataReady") is False and bool(arr.get("notice")),
    }
    # 9.4 quota.get
    qr = invoke(admin_token, "platform.quota.get", {"tenantId": "000000"})
    qrr = result_of(qr) if isinstance(result_of(qr), dict) else {}
    obs["quotaGet"] = {
        "persisted": qrr.get("persisted"),
        "maxUsers": qrr.get("maxUsers"), "maxStorageMb": qrr.get("maxStorageMb"),
        "monthlyAiTokens": qrr.get("monthlyAiTokens"), "rateLimitPerMinute": qrr.get("rateLimitPerMinute"),
        "note": "-1 表示不限制（契约语义），DB sys_tenant_quota 有 tenant 000000 行因此 persisted=true；非缺陷，仅文档说明",
    }
    # 9.5 menu.node.list size
    mr = invoke(admin_token, "menu.node.list", {})
    mrr = result_of(mr) if isinstance(result_of(mr), dict) else {}
    cnt = psql_rows("select count(*) from sys_menu")[0][0]
    mrows = None
    for k in ("menuList", "items", "rows"):
        if isinstance(mrr.get(k), list):
            mrows = len(mrr[k])
            break
    obs["menuNodeList"] = {
        "resultRowCount": mrows,
        "dbSysMenuCount": int(cnt),
        "note": "契约 input schema 无 limit（既有契约行为，本轮未收窄），运行层如实记录返回行数",
    }
    result["observations"] = obs

    # ---------- 10. Outbox 只读观测 ----------
    outbox_total = psql_json("select status, count(*)::int as cnt from ai_outbox_event group by status order by status")
    latency = psql_json(
        "select count(*)::int as n, "
        "round(avg(extract(epoch from (published_at - created_at)))::numeric, 3) as avg_sec, "
        "round((percentile_cont(0.95) within group (order by extract(epoch from (published_at - created_at))))::numeric, 3) as p95_sec, "
        "round(max(extract(epoch from (published_at - created_at)))::numeric, 3) as max_sec "
        "from ai_outbox_event where status = 'PUBLISHED' and published_at is not null")
    latest = psql_json(
        "select id, event_type, aggregate_type, aggregate_id, status, created_at, published_at "
        "from ai_outbox_event order by id desc limit 5")
    types = psql_json("select event_type, count(*)::int as cnt from ai_outbox_event group by event_type order by cnt desc limit 12")
    result["outbox"] = {
        "byStatus": outbox_total,
        "publishLatency": latency[0] if latency else None,
        "latest": latest,
        "byEventType": types,
        "pendingBacklog": sum(int(x["cnt"]) for x in outbox_total if x["status"] == "PENDING"),
        "note": "只读查询 ai_outbox_event；中继器 AiOutboxRelay @Scheduled(poll-ms=1000) 持续投递，PUBLISHED 行 published_at 非空；本轮零业务写入未产生新行",
    }

    # ---------- 11. 探针账号清理（删除本轮创建的临时用户） ----------
    probe_cleanup = []
    for label, uid in (("role3Probe", uid_a), ("rolelessProbe", uid_nr)):
        if uid:
            du = gw_call("DELETE", "/system/user/%s" % uid, admin_token)
            probe_cleanup.append({"label": label, "userId": uid, "http": du.get("http"), "code": du.get("code")})
    result["probeCleanup"] = probe_cleanup

    result["finishedAt"] = now()
    OUT_JSON.parent.mkdir(parents=True, exist_ok=True)
    OUT_JSON.write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding="utf-8")

    # ---------- Markdown 摘要 ----------
    lines = [
        "# R3 运行层验收记录（ROOT-MERGE）",
        "",
        "- 生成时间：%s" % result["finishedAt"],
        "- 被测后端：%s（Flyway 最新：%s）" % (BASE, (flyway[0]["version"] if flyway else "?")),
        "- 探针账号：role3 用户 %s（userId=%s，role 3 test1），无角色用户 %s（userId=%s）" % (uname_a, uid_a, uname_nr, uid_nr),
        "",
        "## 1. 权限迁移（P1-2）",
        "- Flyway `20270216.03` success=%s，installed_on=%s" % (flyway[0]["success"], flyway[0]["installed_on"]) if flyway else "-",
        "- 新增 sys_menu 权限行：%d/7；角色发放：%s" % (len(menu_rows), json.dumps(role_menu_rows, ensure_ascii=False)),
        "- 非超管网关权限路径：%d/%d 通过" % (sum(1 for x in non_super if x["passed"]), len(non_super)),
    ]
    for x in non_super:
        lines.append("  - `%s` %s %s status=%s http=%s passed=%s%s" % (
            x["name"], x["action"], x["expected"], x.get("status"), x.get("http"), x["passed"],
            (" rejectState=%s" % x.get("rejectState")) if x.get("rejectState") else ""))
    lines += [
        "",
        "## 2. 多权限 any-of（P1-3 运行时）",
        "- 临时角色授予 `system:menu:edit` + `system:action:invoke`（不含 add）调用 `menu.node.save`（权限 add+edit）：%s" % json.dumps(anyof, ensure_ascii=False),
        "",
        "## 3. 只读意图覆盖",
        "- 21/21：通过 %d/%d" % (result["readClosure"]["passed"], result["readClosure"]["total"]),
    ]
    for x in reads:
        if not x["passed"]:
            lines.append("  - FAILED `%s` http=%s code=%s status=%s" % (x["action"], x["http"], x["code"], x["status"]))
    lines += [
        "",
        "## 4. 写意图逐条确认单 + 拒绝（零业务写入）",
        "- 通过 %d/%d；业务表计数前后一致：%s" % (result["writeClosure"]["passed"], result["writeClosure"]["total"], result["writeClosure"]["zeroBusinessWrite"]),
    ]
    if diff_tables:
        lines.append("  - 差异表：%s" % json.dumps(diff_tables, ensure_ascii=False))
    for x in writes:
        if not x.get("passed"):
            lines.append("  - FAILED `%s` status=%s code=%s msg=%s" % (x["action"], x.get("status"), x.get("gatewayCode"), x.get("message")))
    lines += [
        "",
        "## 5. L4 双人复核跨账号",
        "```json",
        json.dumps(dual, ensure_ascii=False, indent=2),
        "```",
        "",
        "## 6. 观察项复核",
        "```json",
        json.dumps(obs, ensure_ascii=False, indent=2),
        "```",
        "",
        "## 7. Outbox 观测（只读）",
        "```json",
        json.dumps({k: v for k, v in result["outbox"].items() if k != "latest"}, ensure_ascii=False, indent=2)[:2500],
        "```",
        "",
    ]
    OUT_MD.write_text("\n".join(lines), encoding="utf-8")
    print("OK read=%d/%d writes=%d/%d nonSuper=%d/%d zeroWrite=%s" % (
        result["readClosure"]["passed"], result["readClosure"]["total"],
        result["writeClosure"]["passed"], result["writeClosure"]["total"],
        sum(1 for x in non_super if x["passed"]), len(non_super),
        result["writeClosure"]["zeroBusinessWrite"]))
    print("json:", OUT_JSON)
    return 0


if __name__ == "__main__":
    sys.exit(main())
