#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-13-02 生成式 UI 分享、固定与注入防护 —— 真实运行证据升级脚本。

对运行中的 8083 Spring Boot 服务真实执行：
  DRAFT 视图 pin/share 被拒 -> PUBLISHED 视图保存 -> pin 成功 ->
  share 首次 ACL(public/users/depts/roles) 继承 owner-scope -> 正确 ACL 用户 probe1 可解析、
  非授权同租户用户 probe2 被拒 UI_SHARE_FORBIDDEN -> 二次 share 试图放大 public/追加用户/部门/角色
  被收窄为交集(narrowed=true, inheritedFrom=previous-share-acl) -> 更新视图 version+1 且旧分享失效
  (old token 解析 UI_SHARE_NOT_FOUND, pin/share 因 invalidated 被拒) -> 撤销 share 后解析被拒 ->
  过期分享解析 UI_SHARE_EXPIRED -> 非 owner 同租户编辑者 pin/share/update/revoke 被拒 UI_OWNER_REQUIRED ->
  恶意 schema/恶意 intent 拒绝 -> share ACL 非白名单键被丢弃 -> 无角色/无效 token 拒绝 ->
  psql 回读 sys_ui_schema_view。全部通过才把 summary.json 升为 E-A 并移除 overclaim。

如实边界：
  - update 仅递增 version 并使旧分享失效，不保存历史版本快照/回滚（versionHistoryPersisted=false）；
  - 「原视图 ACL」以上一次分享 ACL 边界为准（表内无独立视图 ACL 列）；
  - 未运行浏览器页面（browserE2e=false），E2E 为真实 HTTP + psql 回读。
用法：py scripts/ai-native/live_d11302_ui_share.py
"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import live_d1_common as C  # noqa: E402

TASK = "D1-13-02"
TAG = "d11302"
SCRIPT = "scripts/ai-native/live_d11302_ui_share.py"
SFX = "w5uis-%s" % C.new_suffix()
RUN_ID = C.new_run_id()
TOKEN_RE = re.compile(r"uiv_[0-9a-f]{16,}")
NOT_COVERED = [
    "update 仅递增 version 并使旧分享失效，不保存历史版本快照/回滚",
    "「原视图 ACL」以上一次分享 ACL 边界为准（sys_ui_schema_view 无独立视图 ACL 列）",
    "未运行前端渲染器/浏览器页面（browserE2e=false）；E2E 为真实 HTTP + psql 回读",
    "未做跨租户分享解析用例（本次为同租户 ACL 收窄/越权/owner 校验）",
]


def as_int(v, default: int = 0) -> int:
    try:
        return int(float(v))
    except Exception:
        return default


def mask_share(obj):
    if isinstance(obj, dict):
        out = {}
        for k, v in obj.items():
            if k == "shareToken" and isinstance(v, str):
                out[k] = v[:8] + "***len=%d" % len(v)
            elif k == "shareUrl" and isinstance(v, str):
                out[k] = "/ui/shared/" + v.rsplit("/", 1)[-1][:8] + "***"
            else:
                out[k] = mask_share(v)
        return out
    if isinstance(obj, list):
        return [mask_share(x) for x in obj]
    return obj


def mask_path(p: str) -> str:
    return TOKEN_RE.sub(lambda m: m.group(0)[:8] + "***", p or "")


def slim(r: dict, max_chars: int = 1800) -> dict:
    return C.slim(mask_share(r), max_chars=max_chars)


class Flow:
    def __init__(self):
        self.steps = []

    def add(self, step, description, method, path, body, resp, assertions, expected, db_obs=None,
            max_chars=1800):
        checks = {k: bool(v) for k, v in assertions.items()}
        entry = {
            "step": step,
            "description": description,
            "request": {"method": method, "path": mask_path(path), "body": body},
            "expected": expected,
            "response": slim(resp, max_chars=max_chars),
            "assertions": checks,
            "passed": all(checks.values()),
        }
        if db_obs is not None:
            entry["dbObservation"] = db_obs
        self.steps.append(entry)
        return resp

    def add_db(self, step, description, sql, expected, assertions, max_rows=None):
        res = C.psql_json(sql)
        rows = res.get("rows")
        shown = rows if (max_rows is None or not isinstance(rows, list)) else rows[:max_rows]
        checks = {k: bool(v) for k, v in assertions.items()}
        obs = {"label": step, "sql": sql, "ok": res.get("ok"), "rows": shown}
        entry = {
            "step": step,
            "description": description,
            "request": {"method": "SQL(SELECT)", "path": sql, "body": None},
            "expected": expected,
            "response": {"http": 200 if res.get("ok") else 500, "code": 200 if res.get("ok") else 500,
                         "msg": "psql", "data": shown, "ms": 0},
            "dbObservation": obs,
            "assertions": checks,
            "passed": all(checks.values()),
        }
        self.steps.append(entry)
        return obs

    def finish_db_step(self, step_name, checks):
        for s in reversed(self.steps):
            if s["step"] == step_name:
                s["assertions"] = {k: bool(v) for k, v in checks.items()}
                s["passed"] = all(checks.values())
                break

    def e2e_payload(self):
        flat = {}
        db_readbacks = []
        for s in self.steps:
            for k, v in s["assertions"].items():
                flat["%s:%s" % (s["step"], k)] = bool(v)
            if s.get("dbObservation"):
                db_readbacks.append(s["dbObservation"])
        passed = all(flat.values())
        return {
            "task": TASK,
            "check": "E-E2E",
            "status": "passed" if passed else "failed",
            "executionKind": "live HTTP E2E against running 8083 Spring Boot service with PostgreSQL psql readback",
            "httpE2e": True,
            "dbE2e": True,
            "browserE2e": False,
            "endpoint": "/ui-schema/views/{id}/pin|share|revoke, /ui-schema/shared/{token}",
            "executedAt": C.now(),
            "environment": {
                "base": C.BASE,
                "database": "postgresql://127.0.0.1:5432/postgres",
                "auth": "POST /auth/login (admin superadmin owner; probe1/probe2 roleIds=[3] same tenant; roleless; share tokens masked)",
            },
            "runId": RUN_ID,
            "suffix": SFX,
            "steps": self.steps,
            "dbReadbacks": db_readbacks,
            "assertions": flat,
            "totalAssertions": len(flat),
            "passedAssertions": sum(1 for v in flat.values() if v),
            "failedAssertions": [k for k, v in flat.items() if not v],
            "summary": "%d real HTTP/SQL steps, %d psql readbacks, assertions %d/%d passed"
                       % (len(self.steps), len(db_readbacks), sum(1 for v in flat.values() if v), len(flat)),
            "notCovered": NOT_COVERED,
        }


def schema(title: str, text: str) -> dict:
    return {"component": "page", "title": title, "children": [
        {"component": "text", "content": text},
        {"component": "button", "label": "关闭", "action": "none"}],
        "fallbackRoute": "/workai/legacy"}


def main() -> int:
    admin_tok = C.login_admin()
    meta = {"runId": RUN_ID, "generatedAt": C.now(), "base": C.BASE, "suffix": SFX}
    probe1_info, probe1_tok = C.ensure_probe_user(admin_tok, "sp_%s" % SFX, [3])
    probe2_info, probe2_tok = C.ensure_probe_user(admin_tok, "sq_%s" % SFX, [3])
    roleless_info, roleless_tok = C.ensure_probe_user(admin_tok, "snr_%s" % SFX, None)
    uid_res = C.psql_json(
        "select coalesce(json_agg(t),'[]'::json) from (select user_id::text as user_id, user_name, dept_id::text as dept_id "
        "from sys_user where user_name in ('sp_%s','sq_%s','snr_%s')) t;" % (SFX, SFX, SFX))
    uid_map = {}
    if isinstance(uid_res.get("rows"), list):
        for row in uid_res["rows"]:
            if isinstance(row, dict):
                uid_map[row.get("user_name")] = str(row.get("user_id"))
    uid1 = uid_map.get("sp_%s" % SFX)
    uid2 = uid_map.get("sq_%s" % SFX)
    if not (admin_tok and probe1_tok and probe2_tok and roleless_tok and uid1 and uid2):
        raise SystemExit("probe users not ready: p1=%s p2=%s nr=%s uid1=%s uid2=%s"
                         % (bool(probe1_tok), bool(probe2_tok), bool(roleless_tok), uid1, uid2))

    flow = Flow()
    schema_a = schema("W5 分享视图 %s" % SFX, "分享内容第一版 %s" % SFX)
    schema_a2 = schema("W5 分享视图 v2 %s" % SFX, "更新后的第二版内容 %s" % SFX)
    schema_draft = schema("W5 DRAFT 视图 %s" % SFX, "draft 内容")
    schema_c = schema("W5 撤销视图 %s" % SFX, "撤销测试内容 %s" % SFX)

    # 1) DRAFT 视图：pin / share 均被拒
    r_save_a = C.post("/ui-schema/views", {"name": "w5-share-draft-%s" % SFX, "schema": schema_draft, "publish": False},
                      token=admin_tok)
    d_sa = r_save_a.get("data") if isinstance(r_save_a.get("data"), dict) else {}
    vid_a = d_sa.get("viewId")
    flow.add("save_draft_view", "保存 DRAFT 视图（用于验证未发布固定/分享被拒）", "POST", "/ui-schema/views",
             {"name": "w5-share-draft-%s" % SFX, "schema": schema_draft, "publish": False}, r_save_a,
             {"http_ok": C.ok(r_save_a), "view_id_returned": vid_a is not None,
              "status_draft": str(d_sa.get("status")) == "DRAFT"},
             "HTTP 200 + code 200; status=DRAFT; viewId 非空")
    r_pin_a = C.post("/ui-schema/views/%s/pin" % vid_a, token=admin_tok)
    flow.add("pin_draft_rejected", "DRAFT 视图 pin 被 UI_PIN_REQUIRES_PUBLISHED 拒绝", "POST",
             "/ui-schema/views/%s/pin" % vid_a, None, r_pin_a,
             {"rejected": C.rejected(r_pin_a),
              "error_code": "UI_PIN_REQUIRES_PUBLISHED" in str(r_pin_a.get("msg") or "")},
             "拒绝并返回 UI_PIN_REQUIRES_PUBLISHED")
    r_share_a = C.post("/ui-schema/views/%s/share" % vid_a, {"acl": {"public": False, "users": [uid1]}}, token=admin_tok)
    flow.add("share_draft_rejected", "DRAFT 视图 share 被 UI_SHARE_REQUIRES_PUBLISHED 拒绝", "POST",
             "/ui-schema/views/%s/share" % vid_a, {"acl": {"public": False, "users": [uid1]}}, r_share_a,
             {"rejected": C.rejected(r_share_a),
              "error_code": "UI_SHARE_REQUIRES_PUBLISHED" in str(r_share_a.get("msg") or "")},
             "拒绝并返回 UI_SHARE_REQUIRES_PUBLISHED")

    # 2) 保存 PUBLISHED 视图 B，pin 成功
    r_save_b = C.post("/ui-schema/views", {"name": "w5-share-%s" % SFX, "schema": schema_a, "publish": True},
                      token=admin_tok)
    d_sb = r_save_b.get("data") if isinstance(r_save_b.get("data"), dict) else {}
    vid_b = d_sb.get("viewId")
    flow.add("save_published_view", "保存 PUBLISHED 视图 B（admin 为 owner）", "POST", "/ui-schema/views",
             {"name": "w5-share-%s" % SFX, "schema": schema_a, "publish": True}, r_save_b,
             {"http_ok": C.ok(r_save_b), "view_id_returned": vid_b is not None,
              "status_published": str(d_sb.get("status")) == "PUBLISHED",
              "owner_admin": str(d_sb.get("owner")) == "1",
              "fallback_route": d_sb.get("fallbackRoute") == "/workai/legacy"},
             "HTTP 200 + code 200; status=PUBLISHED; owner=1; fallbackRoute=/workai/legacy")
    if not (vid_a and vid_b):
        raise SystemExit("save view failed: A=%s B=%s" % (vid_a, vid_b))
    r_pin_b = C.post("/ui-schema/views/%s/pin" % vid_b, token=admin_tok)
    d_pin_b = r_pin_b.get("data") if isinstance(r_pin_b.get("data"), dict) else {}
    flow.add("pin_published_view", "已发布视图 pin 成功：pinned=true", "POST", "/ui-schema/views/%s/pin" % vid_b,
             None, r_pin_b,
             {"http_ok": C.ok(r_pin_b), "pinned_true": d_pin_b.get("pinned") is True,
              "status_published": str(d_pin_b.get("status")) == "PUBLISHED"},
             "HTTP 200 + code 200; pinned=true; status=PUBLISHED")

    # 3) 首次 share：ACL 继承 owner-scope
    acl1 = {"public": False, "users": [uid1], "depts": [], "roles": []}
    r_sh1 = C.post("/ui-schema/views/%s/share" % vid_b, {"acl": acl1}, token=admin_tok)
    d_sh1 = r_sh1.get("data") if isinstance(r_sh1.get("data"), dict) else {}
    tok_b1 = d_sh1.get("shareToken")
    acl_sh1 = d_sh1.get("shareAcl") if isinstance(d_sh1.get("shareAcl"), dict) else {}
    meta_sh1 = acl_sh1.get("_meta") if isinstance(acl_sh1.get("_meta"), dict) else {}
    flow.add("share_first_owner_scope", "首次 share：记录 ACL 继承来源 owner-scope，未收窄，token=uiv_*", "POST",
             "/ui-schema/views/%s/share" % vid_b, {"acl": acl1}, r_sh1,
             {"http_ok": C.ok(r_sh1), "token_uiv": isinstance(tok_b1, str) and tok_b1.startswith("uiv_"),
              "acl_inherited_true": d_sh1.get("aclInherited") is True,
              "inherited_from_owner_scope": d_sh1.get("aclInheritedFrom") == "view:%s:owner-scope" % vid_b,
              "narrowed_false": d_sh1.get("aclNarrowed") is False,
              "stored_acl": acl_sh1.get("public") is False and acl_sh1.get("users") == [uid1]
              and acl_sh1.get("depts") == [] and acl_sh1.get("roles") == [],
              "stored_meta": meta_sh1.get("inheritedFrom") == "view:%s:owner-scope" % vid_b
              and meta_sh1.get("narrowed") is False,
              "share_url": str(d_sh1.get("shareUrl") or "").startswith("/ui/shared/uiv_")},
             "HTTP 200 + code 200; shareToken=uiv_*; aclInherited=true; aclInheritedFrom=view:%s:owner-scope; aclNarrowed=false; shareAcl 仅含授权 users=[%s]" % (vid_b, uid1))
    if not tok_b1:
        raise SystemExit("share B first failed: %s" % slim(r_sh1, 500))

    # 4) 正确 ACL 用户 probe1 解析成功；非授权 probe2 被拒
    r_res_p1 = C.get("/ui-schema/shared/%s" % tok_b1, token=probe1_tok)
    d_res_p1 = r_res_p1.get("data") if isinstance(r_res_p1.get("data"), dict) else {}
    flow.add("resolve_shared_authorized_probe1", "ACL 白名单用户 probe1 解析分享 token：返回视图与 schema", "GET",
             "/ui-schema/shared/%s" % tok_b1, None, r_res_p1,
             {"http_ok": C.ok(r_res_p1), "view_id_matches": str(d_res_p1.get("viewId")) == str(vid_b),
              "schema_matches": d_res_p1.get("schema") == schema_a,
              "acl_inherited_true": d_res_p1.get("aclInherited") is True,
              "inherited_from_owner_scope": d_res_p1.get("aclInheritedFrom") == "view:%s:owner-scope" % vid_b,
              "narrowed_false": d_res_p1.get("aclNarrowed") is False,
              "fallback_legacy": d_res_p1.get("fallbackRoute") == "/workai/legacy",
              "permission_boundary": d_res_p1.get("permissionBoundary") == "server-side schema + action policy"},
             "HTTP 200 + code 200; viewId=%s; schema 一致; aclInheritedFrom=view:%s:owner-scope; aclNarrowed=false; fallbackRoute=/workai/legacy" % (vid_b, vid_b))
    r_res_p2 = C.get("/ui-schema/shared/%s" % tok_b1, token=probe2_tok)
    flow.add("resolve_shared_unauthorized_probe2", "同租户非 ACL 用户 probe2 解析分享 token 被 UI_SHARE_FORBIDDEN 拒绝", "GET",
             "/ui-schema/shared/%s" % tok_b1, None, r_res_p2,
             {"rejected": C.rejected(r_res_p2),
              "error_code": "UI_SHARE_FORBIDDEN" in str(r_res_p2.get("msg") or "")},
             "拒绝并返回 UI_SHARE_FORBIDDEN")

    # 5) 二次 share 试图放大 ACL -> 被收窄为交集
    acl2 = {"public": True, "users": [uid1, uid2], "depts": ["103"], "roles": ["test1"]}
    r_sh2 = C.post("/ui-schema/views/%s/share" % vid_b, {"acl": acl2}, token=admin_tok)
    d_sh2 = r_sh2.get("data") if isinstance(r_sh2.get("data"), dict) else {}
    tok_b2 = d_sh2.get("shareToken")
    acl_sh2 = d_sh2.get("shareAcl") if isinstance(d_sh2.get("shareAcl"), dict) else {}
    meta_sh2 = acl_sh2.get("_meta") if isinstance(acl_sh2.get("_meta"), dict) else {}
    flow.add("share_second_narrowed", "二次 share 试图放大 public/追加用户/部门/角色：被收窄为与上次 ACL 交集（public=false, users 仅 uid1），narrowed=true",
             "POST", "/ui-schema/views/%s/share" % vid_b, {"acl": acl2}, r_sh2,
             {"http_ok": C.ok(r_sh2), "token_uiv": isinstance(tok_b2, str) and tok_b2.startswith("uiv_"),
              "different_token": tok_b2 != tok_b1,
              "narrowed_true": d_sh2.get("aclNarrowed") is True,
              "inherited_from_previous": d_sh2.get("aclInheritedFrom") == "view:%s:previous-share-acl" % vid_b,
              "public_remains_false": acl_sh2.get("public") is False,
              "users_narrowed_to_uid1": acl_sh2.get("users") == [uid1],
              "depts_empty": acl_sh2.get("depts") == [],
              "roles_empty": acl_sh2.get("roles") == [],
              "meta_narrowed": meta_sh2.get("inheritedFrom") == "view:%s:previous-share-acl" % vid_b
              and meta_sh2.get("narrowed") is True},
             "HTTP 200 + code 200; 新 token; aclNarrowed=true; aclInheritedFrom=view:%s:previous-share-acl; shareAcl.public=false; users=[%s]; depts=[]; roles=[]" % (vid_b, uid1))
    r_res_p2_n = C.get("/ui-schema/shared/%s" % tok_b2, token=probe2_tok)
    flow.add("resolve_narrowed_probe2_still_forbidden", "收窄后 probe2 仍不可解析（追加用户被裁剪）", "GET",
             "/ui-schema/shared/%s" % tok_b2, None, r_res_p2_n,
             {"rejected": C.rejected(r_res_p2_n),
              "error_code": "UI_SHARE_FORBIDDEN" in str(r_res_p2_n.get("msg") or "")},
             "拒绝并返回 UI_SHARE_FORBIDDEN")
    r_res_p1_n = C.get("/ui-schema/shared/%s" % tok_b2, token=probe1_tok)
    d_res_p1_n = r_res_p1_n.get("data") if isinstance(r_res_p1_n.get("data"), dict) else {}
    flow.add("resolve_narrowed_probe1_ok", "收窄后 probe1 仍可解析；响应如实返回 aclNarrowed=true 与 previous-share-acl 来源", "GET",
             "/ui-schema/shared/%s" % tok_b2, None, r_res_p1_n,
             {"http_ok": C.ok(r_res_p1_n), "view_id_matches": str(d_res_p1_n.get("viewId")) == str(vid_b),
              "narrowed_true": d_res_p1_n.get("aclNarrowed") is True,
              "inherited_from_previous": d_res_p1_n.get("aclInheritedFrom") == "view:%s:previous-share-acl" % vid_b,
              "schema_matches": d_res_p1_n.get("schema") == schema_a},
             "HTTP 200 + code 200; viewId=%s; aclNarrowed=true; aclInheritedFrom=view:%s:previous-share-acl" % (vid_b, vid_b))

    # 6) 更新视图 -> 版本 +1，旧分享失效
    r_upd = C.call("PUT", "/ui-schema/views/%s" % vid_b, {"schema": schema_a2, "publish": True}, token=admin_tok)
    d_upd = r_upd.get("data") if isinstance(r_upd.get("data"), dict) else {}
    flow.add("update_view_invalidates_share", "PUT 更新视图：version=2、invalidated=true、shareToken 清空；如实标注无历史快照/回滚",
             "PUT", "/ui-schema/views/%s" % vid_b, {"schema": schema_a2, "publish": True}, r_upd,
             {"http_ok": C.ok(r_upd), "version_2": as_int(d_upd.get("version")) == 2,
              "status_published": str(d_upd.get("status")) == "PUBLISHED",
              "invalidated_true": d_upd.get("invalidated") is True,
              "share_token_null": d_upd.get("shareToken") is None,
              "schema_updated": d_upd.get("schema") == schema_a2,
              "version_history_false": d_upd.get("versionHistoryPersisted") is False,
              "version_rollback_false": d_upd.get("versionRollbackSupported") is False,
              "version_note_present": bool(d_upd.get("versionNote"))},
             "HTTP 200 + code 200; version=2; invalidated=true; shareToken=null; schema 更新为 v2; versionHistoryPersisted=false; versionRollbackSupported=false")
    r_old_tok = C.get("/ui-schema/shared/%s" % tok_b2, token=probe1_tok)
    flow.add("old_share_invalid_after_update", "更新后旧分享 token 解析失败（shareToken 清空且 invalidated=true；拒绝码为 UI_SHARE_NOT_FOUND 或 UI_SHARE_INVALIDATED）", "GET",
             "/ui-schema/shared/%s" % tok_b2, None, r_old_tok,
             {"rejected": C.rejected(r_old_tok),
              "error_code_invalidated_or_not_found": any(k in str(r_old_tok.get("msg") or "")
                                                         for k in ("UI_SHARE_NOT_FOUND", "UI_SHARE_INVALIDATED"))},
             "拒绝并返回 UI_SHARE_NOT_FOUND（源码修复清空分享列后）或 UI_SHARE_INVALIDATED（按 invalidated 标记拒绝）")
    r_pin_inv = C.post("/ui-schema/views/%s/pin" % vid_b, token=admin_tok)
    flow.add("pin_invalidated_rejected", "失效(invalidated=true)视图再次 pin 被 UI_PIN_REQUIRES_PUBLISHED 拒绝", "POST",
             "/ui-schema/views/%s/pin" % vid_b, None, r_pin_inv,
             {"rejected": C.rejected(r_pin_inv),
              "error_code": "UI_PIN_REQUIRES_PUBLISHED" in str(r_pin_inv.get("msg") or "")},
             "拒绝并返回 UI_PIN_REQUIRES_PUBLISHED")
    r_share_inv = C.post("/ui-schema/views/%s/share" % vid_b, {"acl": {"public": True}}, token=admin_tok)
    flow.add("share_invalidated_rejected", "失效(invalidated=true)视图再次 share 被 UI_SHARE_REQUIRES_PUBLISHED 拒绝", "POST",
             "/ui-schema/views/%s/share" % vid_b, {"acl": {"public": True}}, r_share_inv,
             {"rejected": C.rejected(r_share_inv),
              "error_code": "UI_SHARE_REQUIRES_PUBLISHED" in str(r_share_inv.get("msg") or "")},
             "拒绝并返回 UI_SHARE_REQUIRES_PUBLISHED")

    # 7) 撤销 share 流程（新视图 C）
    r_save_c = C.post("/ui-schema/views", {"name": "w5-revoke-%s" % SFX, "schema": schema_c, "publish": True},
                      token=admin_tok)
    d_sc = r_save_c.get("data") if isinstance(r_save_c.get("data"), dict) else {}
    vid_c = d_sc.get("viewId")
    flow.add("save_view_c", "保存 PUBLISHED 视图 C（用于撤销/过期/owner 校验）", "POST", "/ui-schema/views",
             {"name": "w5-revoke-%s" % SFX, "schema": schema_c, "publish": True}, r_save_c,
             {"http_ok": C.ok(r_save_c), "view_id_returned": vid_c is not None,
              "status_published": str(d_sc.get("status")) == "PUBLISHED"},
             "HTTP 200 + code 200; status=PUBLISHED")
    if not vid_c:
        raise SystemExit("save view C failed")

    acl_c_req = {"public": False, "users": [uid1], "html": "<b>x</b>", "evilKey": "x"}
    r_sh_c1 = C.post("/ui-schema/views/%s/share" % vid_c, {"acl": acl_c_req}, token=admin_tok)
    d_sh_c1 = r_sh_c1.get("data") if isinstance(r_sh_c1.get("data"), dict) else {}
    tok_c1 = d_sh_c1.get("shareToken")
    acl_sh_c1 = d_sh_c1.get("shareAcl") if isinstance(d_sh_c1.get("shareAcl"), dict) else {}
    flow.add("share_c_acl_whitelist_keys", "share C：ACL 非白名单键(html/evilKey)被丢弃，只保留 public/users/depts/roles+_meta", "POST",
             "/ui-schema/views/%s/share" % vid_c, {"acl": acl_c_req}, r_sh_c1,
             {"http_ok": C.ok(r_sh_c1), "token_uiv": isinstance(tok_c1, str) and tok_c1.startswith("uiv_"),
              "acl_keys_whitelisted_only": set(acl_sh_c1.keys()).issubset({"public", "users", "depts", "roles", "_meta"}),
              "html_dropped": "html" not in acl_sh_c1, "evil_dropped": "evilKey" not in acl_sh_c1,
              "users_kept": acl_sh_c1.get("users") == [uid1],
              "inherited_from_owner_scope": d_sh_c1.get("aclInheritedFrom") == "view:%s:owner-scope" % vid_c,
              "narrowed_false": d_sh_c1.get("aclNarrowed") is False},
             "HTTP 200 + code 200; shareAcl 键仅 public/users/depts/roles/_meta；html/evilKey 被丢弃；users=[%s]" % uid1)
    if not tok_c1:
        raise SystemExit("share C failed")
    r_res_c1 = C.get("/ui-schema/shared/%s" % tok_c1, token=probe1_tok)
    d_res_c1 = r_res_c1.get("data") if isinstance(r_res_c1.get("data"), dict) else {}
    flow.add("resolve_c_probe1_ok", "share C 后 probe1 解析成功", "GET", "/ui-schema/shared/%s" % tok_c1, None,
             r_res_c1,
             {"http_ok": C.ok(r_res_c1), "view_id_matches": str(d_res_c1.get("viewId")) == str(vid_c),
              "schema_matches": d_res_c1.get("schema") == schema_c,
              "inherited_from_owner_scope": d_res_c1.get("aclInheritedFrom") == "view:%s:owner-scope" % vid_c},
             "HTTP 200 + code 200; viewId=%s; schema 一致; aclInheritedFrom=view:%s:owner-scope" % (vid_c, vid_c))
    r_rev1 = C.post("/ui-schema/views/%s/revoke" % vid_c, token=admin_tok)
    d_rev1 = r_rev1.get("data") if isinstance(r_rev1.get("data"), dict) else {}
    flow.add("revoke_share_c", "POST /ui-schema/views/{id}/revoke 撤销分享：shared=false, revoked=true", "POST",
             "/ui-schema/views/%s/revoke" % vid_c, None, r_rev1,
             {"http_ok": C.ok(r_rev1), "revoked_true": d_rev1.get("revoked") is True,
              "shared_false": d_rev1.get("shared") is False,
              "view_id_matches": str(d_rev1.get("viewId")) == str(vid_c)},
             "HTTP 200 + code 200; viewId=%s; shared=false; revoked=true" % vid_c)
    r_res_rev = C.get("/ui-schema/shared/%s" % tok_c1, token=probe1_tok)
    flow.add("resolve_after_revoke_rejected", "撤销后原分享 token 解析被 UI_SHARE_NOT_FOUND 拒绝", "GET",
             "/ui-schema/shared/%s" % tok_c1, None, r_res_rev,
             {"rejected": C.rejected(r_res_rev),
              "error_code": "UI_SHARE_NOT_FOUND" in str(r_res_rev.get("msg") or "")},
             "拒绝并返回 UI_SHARE_NOT_FOUND（需 share_token 已从库中置空；修复前 updateById 跳过 null 会导致仍可解析）")

    # 8) 过期分享：expiresAt 2020-01-01 -> UI_SHARE_EXPIRED
    r_sh_c2 = C.post("/ui-schema/views/%s/share" % vid_c,
                     {"acl": {"public": False, "users": [uid1]}, "expiresAt": "2020-01-01T00:00:00"}, token=admin_tok)
    d_sh_c2 = r_sh_c2.get("data") if isinstance(r_sh_c2.get("data"), dict) else {}
    tok_c2 = d_sh_c2.get("shareToken")
    flow.add("share_c_with_past_expiry", "share C 设置过期时间 2020-01-01（已过期）", "POST",
             "/ui-schema/views/%s/share" % vid_c,
             {"acl": {"public": False, "users": [uid1]}, "expiresAt": "2020-01-01T00:00:00"}, r_sh_c2,
             {"http_ok": C.ok(r_sh_c2), "token_uiv": isinstance(tok_c2, str) and tok_c2.startswith("uiv_"),
              "expires_at_returned": str(d_sh_c2.get("shareExpiresAt") or "").startswith("2020-01-01")},
             "HTTP 200 + code 200; shareExpiresAt 以 2020-01-01 开头")
    r_res_exp = C.get("/ui-schema/shared/%s" % tok_c2, token=probe1_tok)
    flow.add("resolve_expired_share_rejected", "过期分享 token 解析被 UI_SHARE_EXPIRED 拒绝", "GET",
             "/ui-schema/shared/%s" % tok_c2, None, r_res_exp,
             {"rejected": C.rejected(r_res_exp),
              "error_code": "UI_SHARE_EXPIRED" in str(r_res_exp.get("msg") or "")},
             "拒绝并返回 UI_SHARE_EXPIRED")
    r_rev2 = C.post("/ui-schema/views/%s/revoke" % vid_c, token=admin_tok)
    flow.add("revoke_c_cleanup", "再次撤销 C 清理过期分享", "POST", "/ui-schema/views/%s/revoke" % vid_c, None, r_rev2,
             {"http_ok": C.ok(r_rev2), "revoked_true": (r_rev2.get("data") or {}).get("revoked") is True},
             "HTTP 200 + code 200; revoked=true")

    # 9) 非 owner 同租户编辑者（probe1, role3 有 edit 权限）对 C 的 pin/share/update/revoke 均被 UI_OWNER_REQUIRED 拒绝
    r_own_pin = C.post("/ui-schema/views/%s/pin" % vid_c, token=probe1_tok)
    flow.add("non_owner_pin_rejected", "非 owner(probe1, 同租户有配置编辑权限) pin C 被 UI_OWNER_REQUIRED 拒绝", "POST",
             "/ui-schema/views/%s/pin" % vid_c, None, r_own_pin,
             {"rejected": C.rejected(r_own_pin),
              "error_code": "UI_OWNER_REQUIRED" in str(r_own_pin.get("msg") or "")},
             "拒绝并返回 UI_OWNER_REQUIRED")
    r_own_share = C.post("/ui-schema/views/%s/share" % vid_c, {"acl": {"public": True}}, token=probe1_tok)
    flow.add("non_owner_share_rejected", "非 owner probe1 share C 被 UI_OWNER_REQUIRED 拒绝", "POST",
             "/ui-schema/views/%s/share" % vid_c, {"acl": {"public": True}}, r_own_share,
             {"rejected": C.rejected(r_own_share),
              "error_code": "UI_OWNER_REQUIRED" in str(r_own_share.get("msg") or "")},
             "拒绝并返回 UI_OWNER_REQUIRED")
    r_own_update = C.call("PUT", "/ui-schema/views/%s" % vid_c, {"schema": schema_c, "publish": True}, token=probe1_tok)
    flow.add("non_owner_update_rejected", "非 owner probe1 更新 C 被 UI_OWNER_REQUIRED 拒绝", "PUT",
             "/ui-schema/views/%s" % vid_c, {"schema": schema_c, "publish": True}, r_own_update,
             {"rejected": C.rejected(r_own_update),
              "error_code": "UI_OWNER_REQUIRED" in str(r_own_update.get("msg") or "")},
             "拒绝并返回 UI_OWNER_REQUIRED")
    r_own_revoke = C.post("/ui-schema/views/%s/revoke" % vid_c, token=probe1_tok)
    flow.add("non_owner_revoke_rejected", "非 owner probe1 revoke C 被 UI_OWNER_REQUIRED 拒绝", "POST",
             "/ui-schema/views/%s/revoke" % vid_c, None, r_own_revoke,
             {"rejected": C.rejected(r_own_revoke),
              "error_code": "UI_OWNER_REQUIRED" in str(r_own_revoke.get("msg") or "")},
             "拒绝并返回 UI_OWNER_REQUIRED")

    # 10) XSS/注入：恶意 schema 保存/更新被拒，恶意 intent 生成被拒
    malicious_schema = {"component": "page", "title": "xss-save", "children": [
        {"component": "button", "label": "javascript:alert(1)", "action": "none"}]}
    r_save_xss = C.post("/ui-schema/views", {"name": "w5-xss-%s" % SFX, "schema": malicious_schema, "publish": True},
                        token=admin_tok)
    flow.add("save_malicious_schema_rejected", "保存含 javascript: 危险模式的 schema 被 UI_SCHEMA_INVALID 拒绝", "POST",
             "/ui-schema/views", {"name": "w5-xss-%s" % SFX, "schema": malicious_schema, "publish": True}, r_save_xss,
             {"rejected": C.rejected(r_save_xss),
              "error_code": "UI_SCHEMA_INVALID" in str(r_save_xss.get("msg") or "")},
             "拒绝并返回 UI_SCHEMA_INVALID")
    r_upd_xss = C.call("PUT", "/ui-schema/views/%s" % vid_b, {"schema": malicious_schema, "publish": True}, token=admin_tok)
    flow.add("update_malicious_schema_rejected", "更新 B 为含危险模式 schema 被 UI_SCHEMA_INVALID 拒绝", "PUT",
             "/ui-schema/views/%s" % vid_b, {"schema": malicious_schema, "publish": True}, r_upd_xss,
             {"rejected": C.rejected(r_upd_xss),
              "error_code": "UI_SCHEMA_INVALID" in str(r_upd_xss.get("msg") or "")},
             "拒绝并返回 UI_SCHEMA_INVALID")
    r_gen_bad = C.post("/ui-schema/generate", {"intent": "javascript:alert(1)", "taskType": "x"}, token=admin_tok)
    flow.add("generate_malicious_intent_rejected", "generate 恶意 javascript: intent 被 UI_MALICIOUS_INPUT 拒绝", "POST",
             "/ui-schema/generate", {"intent": "javascript:alert(1)", "taskType": "x"}, r_gen_bad,
             {"rejected": C.rejected(r_gen_bad),
              "error_code": "UI_MALICIOUS_INPUT" in str(r_gen_bad.get("msg") or "")},
             "拒绝并返回 UI_MALICIOUS_INPUT")

    # 11) 权限拒绝：无角色用户 / 无效 token
    r_roleless_resolve = C.get("/ui-schema/shared/%s" % tok_c2, token=roleless_tok)
    flow.add("roleless_resolve_rejected", "无角色用户 GET /ui-schema/shared/{token} 被拒绝", "GET",
             "/ui-schema/shared/%s" % tok_c2, None, r_roleless_resolve,
             {"rejected": C.rejected(r_roleless_resolve),
              "forbidden_or_401_403": (r_roleless_resolve.get("http") in (401, 403)
                                       or "FORBIDDEN" in str(r_roleless_resolve.get("msg") or "").upper()
                                       or "权限" in str(r_roleless_resolve.get("msg") or ""))},
             "拒绝（HTTP 401/403 或 FORBIDDEN/权限不足）")
    r_roleless_share = C.post("/ui-schema/views/%s/share" % vid_c, {"acl": {"public": True}}, token=roleless_tok)
    flow.add("roleless_share_rejected", "无角色用户 share 视图被拒绝", "POST", "/ui-schema/views/%s/share" % vid_c,
             {"acl": {"public": True}}, r_roleless_share,
             {"rejected": C.rejected(r_roleless_share)}, "拒绝（非 200 成功）")
    r_bad_tok = C.get("/ui-schema/shared/%s" % tok_c2, token="invalid-token-for-gate-check")
    flow.add("invalid_token_shared_rejected", "无效 token 访问 GET /ui-schema/shared/{token} 被鉴权门禁拒绝", "GET",
             "/ui-schema/shared/%s" % tok_c2, None, r_bad_tok,
             {"http_401_or_403": r_bad_tok.get("http") in (401, 403)}, "HTTP 401/403")

    # 12) psql 回读 sys_ui_schema_view
    ids_sql = "%d,%d,%d" % (int(str(vid_a)), int(str(vid_b)), int(str(vid_c)))
    sql_views = (
        "select coalesce(json_agg(t),'[]'::json) from ("
        "select view_id::text as view_id, name, version, status, owner::text as owner, pinned, invalidated, "
        "(share_token is not null) as has_share_token, share_acl_json, "
        "share_expires_at::text as share_expires_at_text, fallback_route, schema_json "
        "from sys_ui_schema_view where view_id in (%s) order by view_id) t;" % ids_sql)
    obs_v = flow.add_db("db_ui_schema_views", "psql 回读 sys_ui_schema_view：A/B/C 三行版本/状态/pinned/invalidated/share_token/shareAcl/回退路由/schema",
                        sql_views,
                        "A: DRAFT/v1/无分享；B: PUBLISHED/v2/pinned=true/invalidated=true 且 share_token/share_acl_json/share_expires_at 均清空（旧分享失效）；C: PUBLISHED/v1/撤销后 share_token 与 share_acl_json/share_expires_at 为空；owner=1；schema_json B 为 v2",
                        {"db_ok": False})
    rows_v = obs_v.get("rows") if isinstance(obs_v.get("rows"), list) else []
    dbmap = {str(r.get("view_id")): r for r in rows_v if isinstance(r, dict)}
    r_a = dbmap.get(str(vid_a), {})
    r_b = dbmap.get(str(vid_b), {})
    r_c = dbmap.get(str(vid_c), {})
    acl_b_db = r_b.get("share_acl_json")
    meta_b_db = acl_b_db.get("_meta") if isinstance(acl_b_db, dict) else {}
    flow.finish_db_step("db_ui_schema_views", {
        "db_ok": obs_v.get("ok") is True,
        "rows_three": len(rows_v) == 3,
        "draft_row": str(r_a.get("status")) == "DRAFT" and as_int(r_a.get("version")) == 1
        and r_a.get("pinned") is False and r_a.get("invalidated") is False and r_a.get("has_share_token") is False,
        "view_b_version_2": as_int(r_b.get("version")) == 2,
        "view_b_published_invalidated": str(r_b.get("status")) == "PUBLISHED" and r_b.get("invalidated") is True,
        "view_b_pinned_true": r_b.get("pinned") is True,
        "view_b_share_token_cleared": r_b.get("has_share_token") is False,
        "view_b_share_acl_cleared": acl_b_db is None and meta_b_db == {},
        "view_b_schema_v2": r_b.get("schema_json") == schema_a2,
        "view_c_revoked_cleared": r_c.get("has_share_token") is False and r_c.get("share_acl_json") is None
        and r_c.get("share_expires_at_text") is None,
        "view_c_published_not_invalidated": str(r_c.get("status")) == "PUBLISHED" and r_c.get("invalidated") is False,
        "owners_admin": all(str(r.get("owner")) == "1" for r in rows_v if isinstance(r, dict)),
        "fallback_all_legacy": all(str(r.get("fallback_route")) == "/workai/legacy"
                                   for r in rows_v if isinstance(r, dict)),
    })

    e2e = flow.e2e_payload()

    # 刷新 e_sec / e_parity（同一批真实响应）
    e_sec = {
        "task": TASK,
        "check": "E-SEC XSS/注入/ACL 越权/ACL 收窄/owner 校验/过期/撤销（真实运行）",
        "status": "passed" if all([
            C.rejected(r_res_p2), "UI_SHARE_FORBIDDEN" in str(r_res_p2.get("msg") or ""),
            C.rejected(r_res_p2_n), "UI_SHARE_FORBIDDEN" in str(r_res_p2_n.get("msg") or ""),
            C.rejected(r_old_tok), C.rejected(r_res_rev), C.rejected(r_res_exp),
            C.rejected(r_own_pin), C.rejected(r_own_share), C.rejected(r_own_update), C.rejected(r_own_revoke),
            C.rejected(r_save_xss), C.rejected(r_upd_xss), C.rejected(r_gen_bad),
            set(acl_sh_c1.keys()).issubset({"public", "users", "depts", "roles", "_meta"}),
            C.rejected(r_roleless_resolve), C.rejected(r_roleless_share),
            r_bad_tok.get("http") in (401, 403),
        ]) else "failed",
        **meta,
        "executionKind": "live HTTP security/ACL/ownership attempts against 8083",
        "attempts": [
            {"name": "probe2_resolve_owner_scope_share", "rejected": C.rejected(r_res_p2), "msg": r_res_p2.get("msg")},
            {"name": "probe2_resolve_narrowed_share", "rejected": C.rejected(r_res_p2_n), "msg": r_res_p2_n.get("msg")},
            {"name": "old_token_after_update", "rejected": C.rejected(r_old_tok), "msg": r_old_tok.get("msg")},
            {"name": "token_after_revoke", "rejected": C.rejected(r_res_rev), "msg": r_res_rev.get("msg")},
            {"name": "expired_share", "rejected": C.rejected(r_res_exp), "msg": r_res_exp.get("msg")},
            {"name": "non_owner_pin", "rejected": C.rejected(r_own_pin), "msg": r_own_pin.get("msg")},
            {"name": "non_owner_share", "rejected": C.rejected(r_own_share), "msg": r_own_share.get("msg")},
            {"name": "non_owner_update", "rejected": C.rejected(r_own_update), "msg": r_own_update.get("msg")},
            {"name": "non_owner_revoke", "rejected": C.rejected(r_own_revoke), "msg": r_own_revoke.get("msg")},
            {"name": "save_malicious_schema", "rejected": C.rejected(r_save_xss), "msg": r_save_xss.get("msg")},
            {"name": "update_malicious_schema", "rejected": C.rejected(r_upd_xss), "msg": r_upd_xss.get("msg")},
            {"name": "generate_malicious_intent", "rejected": C.rejected(r_gen_bad), "msg": r_gen_bad.get("msg")},
            {"name": "share_acl_unknown_keys", "requestedKeys": sorted(acl_c_req.keys()),
             "storedKeys": sorted(acl_sh_c1.keys()), "dropped": [k for k in ("html", "evilKey") if k not in acl_sh_c1]},
            {"name": "roleless_resolve", "http": r_roleless_resolve.get("http"), "msg": r_roleless_resolve.get("msg")},
            {"name": "roleless_share", "http": r_roleless_share.get("http"), "msg": r_roleless_share.get("msg")},
            {"name": "invalid_token_resolve", "http": r_bad_tok.get("http")},
        ],
        "sharingObserved": {
            "firstShare": {"aclInheritedFrom": d_sh1.get("aclInheritedFrom"), "aclNarrowed": d_sh1.get("aclNarrowed"),
                           "storedAcl": acl_sh1},
            "secondShareClipped": {"requested": acl2, "aclInheritedFrom": d_sh2.get("aclInheritedFrom"),
                                   "aclNarrowed": d_sh2.get("aclNarrowed"), "storedAcl": acl_sh2},
            "storedAclWhitelistOnly": set(acl_sh_c1.keys()).issubset({"public", "users", "depts", "roles", "_meta"}),
        },
        "probeUsers": {"probe1Authorized": probe1_info, "probe2Unauthorized": probe2_info, "roleless": roleless_info,
                       "probe1UserId": uid1, "probe2UserId": uid2},
        "assertions": {
            "unauthorized_probe2_forbidden": C.rejected(r_res_p2) and C.rejected(r_res_p2_n),
            "acl_narrowed_on_broaden_attempt": d_sh2.get("aclNarrowed") is True and acl_sh2.get("public") is False
            and acl_sh2.get("users") == [uid1] and acl_sh2.get("depts") == [] and acl_sh2.get("roles") == [],
            "share_acl_keys_whitelisted": set(acl_sh_c1.keys()).issubset({"public", "users", "depts", "roles", "_meta"}),
            "old_share_invalid_after_update": C.rejected(r_old_tok),
            "revoked_share_rejected": C.rejected(r_res_rev),
            "expired_share_rejected": C.rejected(r_res_exp),
            "non_owner_all_actions_rejected": all(C.rejected(x) for x in (r_own_pin, r_own_share, r_own_update, r_own_revoke)),
            "malicious_schema_and_intent_rejected": C.rejected(r_save_xss) and C.rejected(r_upd_xss) and C.rejected(r_gen_bad),
            "roleless_and_bad_token_denied": C.rejected(r_roleless_resolve) and C.rejected(r_roleless_share)
            and r_bad_tok.get("http") in (401, 403),
        },
        "notCovered": ["含 HTML 标签载荷由上游过滤器先行净化（参见 D1-13-01 observations）；本卡以 javascript: 模式真实触发 UI_SCHEMA_INVALID/UI_MALICIOUS_INPUT"],
    }

    e_parity = {
        "task": TASK,
        "check": "E-PARITY 分享权限继承/收窄/失效（真实运行）",
        "status": "passed" if all([
            d_sh1.get("aclInheritedFrom") == "view:%s:owner-scope" % vid_b,
            d_sh1.get("aclNarrowed") is False,
            d_sh2.get("aclNarrowed") is True,
            d_sh2.get("aclInheritedFrom") == "view:%s:previous-share-acl" % vid_b,
            C.rejected(r_res_p2) and C.ok(r_res_p1),
            C.rejected(r_old_tok),
        ]) else "failed",
        **meta,
        "executionKind": "live HTTP share ACL inheritance/narrowing + psql readback",
        "aclInherited": ["public", "users", "depts", "roles"],
        "ownerAccess": True,
        "observed": {
            "firstShare": {"inheritedFrom": d_sh1.get("aclInheritedFrom"), "narrowed": d_sh1.get("aclNarrowed"),
                           "resolvedByAuthorized": C.ok(r_res_p1), "resolvedByUnauthorized": C.ok(r_res_p2)},
            "secondShare": {"requestedAcl": acl2, "inheritedFrom": d_sh2.get("aclInheritedFrom"),
                            "narrowed": d_sh2.get("aclNarrowed"), "storedAcl": acl_sh2},
            "updateInvalidatedShare": {"version": d_upd.get("version"), "invalidated": d_upd.get("invalidated"),
                                       "versionHistoryPersisted": d_upd.get("versionHistoryPersisted"),
                                       "versionRollbackSupported": d_upd.get("versionRollbackSupported")},
            "revoke": {"shared": d_rev1.get("shared"), "revoked": d_rev1.get("revoked")},
            "ownerEnforced": all(C.rejected(x) for x in (r_own_pin, r_own_share, r_own_update, r_own_revoke)),
            "tenantScoped": "not_probed_cross_tenant",
        },
        "assertions": {
            "first_share_inherits_owner_scope": d_sh1.get("aclInheritedFrom") == "view:%s:owner-scope" % vid_b,
            "second_share_narrowed_to_intersection": d_sh2.get("aclNarrowed") is True and acl_sh2.get("users") == [uid1]
            and acl_sh2.get("public") is False,
            "acl_enforced_on_resolve": C.ok(r_res_p1) and C.rejected(r_res_p2),
            "update_invalidates_old_share": as_int(d_upd.get("version")) == 2 and d_upd.get("invalidated") is True
            and C.rejected(r_old_tok),
            "revoke_invalidates_old_share": d_rev1.get("revoked") is True and C.rejected(r_res_rev),
            "owner_enforced": all(C.rejected(x) for x in (r_own_pin, r_own_share, r_own_update, r_own_revoke)),
        },
        "notCovered": ["未做跨租户解析用例（tenantScoped=not_probed_cross_tenant）", "未运行前端渲染器（browserE2e=false）"],
    }

    files = [
        C.write_json(TASK, "e_e2e.json", e2e),
        C.write_json(TASK, "e_sec.json", e_sec),
        C.write_json(TASK, "e_parity.json", e_parity),
    ]

    all_pass = e2e["status"] == "passed" and e_sec["status"] == "passed" and e_parity["status"] == "passed"
    C.log(TAG, "e2e=%s(%d/%d) sec=%s parity=%s"
          % (e2e["status"], e2e["passedAssertions"], e2e["totalAssertions"], e_sec["status"], e_parity["status"]))
    if e2e.get("failedAssertions"):
        C.log(TAG, "e2e failed assertions: %s" % e2e["failedAssertions"])

    if all_pass:
        ts = C.now()
        C.update_summary(TASK, {
            "evidenceGrade": "E-A",
            "method": ("真实运行产物：%s 于 %s 对 8083 在线服务执行 /ui-schema 分享/固定真实 HTTP E2E"
                       "（DRAFT pin/share 被拒 → PUBLISHED 视图 pin 成功 → 首次 share ACL 继承 owner-scope → "
                       "probe1 解析成功/probe2 UI_SHARE_FORBIDDEN → 二次 share 放大 public/追加用户部门角色被收窄为交集"
                       " → 更新 version=2 旧分享失效 UI_SHARE_NOT_FOUND → revoke 撤销后解析被拒 → 过期分享 UI_SHARE_EXPIRED "
                       "→ 非 owner probe1 的 pin/share/update/revoke 均 UI_OWNER_REQUIRED → 恶意 schema/intent 拒绝 → "
                       "share ACL 非白名单键丢弃 → 无角色/无效 token 拒绝），psql 回读 sys_ui_schema_view（A/B/C 三行落库与 schema_json）；"
                       "e_sec/e_parity 以同一批真实响应刷新；runId=%s suffix=%s"
                       % (SCRIPT, ts, RUN_ID, SFX)),
            "overclaim": None,
            "verifiedAt": ts,
            "gradedAt": ts[:10],
            "gradedBy": "真实运行证据升级（2026-12-25，%s）：E2E 真实执行，解除 E-B" % SCRIPT,
            "evidenceConfidence": "high",
            "evidenceSummary": {"e_doc": "passed", "e_e2e": e2e["status"], "e_parity": e_parity["status"],
                                "e_sec": e_sec["status"]},
            "liveRun": {"verifiedAt": ts, "runId": RUN_ID,
                        "endpoint": "/ui-schema/views/{id}/pin|share|revoke, /ui-schema/shared/{token}",
                        "script": SCRIPT, "suffix": SFX,
                        "artifacts": ["e_e2e.json", "e_sec.json", "e_parity.json"],
                        "dims": {"E2E": e2e["status"], "SEC": e_sec["status"], "PARITY": e_parity["status"]},
                        "assertions": {"e2e": "%d/%d" % (e2e["passedAssertions"], e2e["totalAssertions"])},
                        "observed": {"draftViewId": vid_a, "sharedViewId": vid_b, "revokedViewId": vid_c,
                                     "firstShareInheritedFrom": d_sh1.get("aclInheritedFrom"),
                                     "secondShareNarrowed": d_sh2.get("aclNarrowed"),
                                     "secondShareStoredAcl": acl_sh2,
                                     "revoked": d_rev1.get("revoked"),
                                     "expiredRejected": "UI_SHARE_EXPIRED" in str(r_res_exp.get("msg") or ""),
                                     "nonOwnerRejected": all(C.rejected(x) for x in (r_own_pin, r_own_share, r_own_update, r_own_revoke)),
                                     "tokensPersisted": False}},
            "regradeResolution": (
                "2026-12-25 解除 E-B：%s 对 8083 真实执行 UI 视图 pin/share/收窄/resolve/更新失效/revoke/过期/owner 校验/"
                "恶意 schema 与 intent 拒绝，并 psql 回读 sys_ui_schema_view；e_e2e.json 为真实 HTTP+DB 产物"
                "（httpE2e=true, dbE2e=true），断言 %d/%d 通过；e_sec/e_parity 以同一批真实响应刷新。原 overclaim"
                "「e_e2e 声明 save→pin→share→resolve→invalidate→revoke 流程实际无运行/单测产物，仅字面量」已由真实运行产物替换。"
                % (SCRIPT, e2e["passedAssertions"], e2e["totalAssertions"])),
            "eAUpgrade": {"at": ts, "previousGrade": "E-B", "newGrade": "E-A",
                          "basis": "真实 HTTP + psql 回读，声明维度 E2E 落盘，overclaim 已解决"},
            "liveEvidence": {"verifiedAt": ts, "runId": RUN_ID, "script": SCRIPT, "files": files,
                             "notCovered": NOT_COVERED},
        })
        C.log(TAG, "summary upgraded to E-A")
        return 0
    C.log(TAG, "assertions failed; summary NOT upgraded (stays E-B)")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
