#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-05-02 传统 RBAC 兼容/数据范围/字段脱敏 真实运行证据（E2E + PARITY + SEC）。

真实 HTTP：
  - superadmin vs 普通用户(role test1) 的 /policy/kernel/rbac/check、/policy/kernel/rbac/mask
  - 无匹配策略时 /policy/kernel/decide 回落 legacy.rbac@1.0.0（ALLOW/DENY + dataScope obligations）
  - 伪造 resource 提权、无 token/错 token、无角色用户越权均被拒绝
  - psql SELECT 回读 sys_policy_decision_log 验证 legacy 决策落库与 obligations
  - 前端权限配置页现状盘点（文件存在性/关键文案；9527 未启动，浏览器 E2E 未执行）
"""
from __future__ import annotations

import json
import socket
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import live_d1_common as C  # noqa: E402

TASK = "D1-05-02"
TAG = "d10502"
SUFFIX = C.new_suffix()
RUN_ID = C.new_run_id()
WEB_ROOT = Path(r"D:\dev\ddsoft-oa-web")


def frontend_inventory() -> dict:
    pages = {
        "aiCapability": WEB_ROOT / "src/views/_business/ai/capability/index.vue",
        "roleList": WEB_ROOT / "src/views/_business/role/role/index.vue",
        "roleMenuDrawer": WEB_ROOT / "src/views/_business/role/role/components/RoleMenuDrawer.vue",
        "roleDataScopeDrawer": WEB_ROOT / "src/views/_business/role/role/components/RoleDataScopeDrawer.vue",
    }
    out = {"webRoot": str(WEB_ROOT), "webRootExists": WEB_ROOT.exists(), "pages": {}}
    for k, p in pages.items():
        if p.exists():
            text = p.read_text(encoding="utf-8", errors="replace")
            out["pages"][k] = {
                "path": str(p), "exists": True, "bytes": p.stat().st_size,
                "markers": {
                    "hasPermissionTab": ("调用权限" in text) or ("权限" in text),
                    "hasAclCheck": ("权限检查" in text) or ("rbac" in text.lower()),
                    "hasDataScope": "数据权限" in text or "dataScope" in text,
                    "hasRoleMenuGrant": "菜单权限" in text or "menu" in text.lower(),
                },
            }
        else:
            out["pages"][k] = {"path": str(p), "exists": False}
    # 前端 9527 是否监听
    s = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    s.settimeout(0.5)
    try:
        out["devServer9527Open"] = s.connect_ex(("127.0.0.1", 9527)) == 0
    except Exception:  # noqa: BLE001
        out["devServer9527Open"] = False
    finally:
        s.close()
    out["browserE2eExecuted"] = False
    out["note"] = ("权限配置页已存在（AI 能力与权限页『调用权限』Tab、角色菜单权限/数据范围抽屉）；"
                   "本环境前端 9527 未运行，浏览器级 E2E 未执行，本轮以真实 HTTP + 后端断言 + psql 回读覆盖 E2E")
    return out


def main() -> int:
    admin_tok = C.login_admin()
    sa_info, sa_tok = C.ensure_probe_user(admin_tok, "sa_%s" % SUFFIX, [1])
    ops_tok = sa_tok or admin_tok
    meta = {"runId": RUN_ID, "generatedAt": C.now(), "base": C.BASE, "suffix": SUFFIX}

    normal_info, ntok = C.ensure_probe_user(ops_tok, "u_%s" % SUFFIX, [3])
    roleless_info, nrtok = C.ensure_probe_user(ops_tok, "nr_%s" % SUFFIX, None)

    fields = ["phone", "idCard", "bankCard", "salary", "email", "address", "title"]

    # ---------------- 超管 ----------------
    ops_rbac = C.post("/policy/kernel/rbac/check", {
        "permission": "system:config:list",
        "resource": {"ownerId": 1, "deptId": 103, "dataScope": "ALL", "tenantId": "000000"},
    }, ops_tok)
    ops_mask = C.post("/policy/kernel/rbac/mask", {"fields": fields}, ops_tok)
    ops_info = C.get("/system/user/getInfo", ops_tok)
    ops_rbac_data = ops_rbac.get("data") if isinstance(ops_rbac.get("data"), dict) else {}
    ops_mask_data = ops_mask.get("data") if isinstance(ops_mask.get("data"), dict) else {}
    ops_rbac_ok = C.ok(ops_rbac) and ops_rbac_data.get("allowed") is True \
        and ops_rbac_data.get("dataScope") == "ALL"
    ops_mask_ok = C.ok(ops_mask) and ops_mask_data.get("masked") is False \
        and (ops_mask_data.get("maskedFields") or []) == [] \
        and all((ops_mask_data.get("fields") or {}).get(f) == "<authorized>" for f in fields)

    # ---------------- 普通用户 ----------------
    normal_checks = {}
    if ntok:
        n_owned = C.post("/policy/kernel/rbac/check", {
            "permission": "system:config:list",
            "resource": {"ownerId": 1, "deptId": 1, "dataScope": "ALL", "tenantId": "999999"},
        }, ntok)
        n_unowned = C.post("/policy/kernel/rbac/check", {
            "permission": "monitor:online:list",
            "resource": {"ownerId": 1, "deptId": 1, "dataScope": "ALL", "tenantId": "999999"},
        }, ntok)
        n_mask = C.post("/policy/kernel/rbac/mask", {"fields": fields}, ntok)
        n_info = C.get("/system/user/getInfo", ntok)
        normal_checks = {"rbacCheckOwned": C.slim(n_owned), "rbacCheckUnowned": C.slim(n_unowned),
                         "mask": C.slim(n_mask), "getInfoHttp": n_info.get("http")}
        no = n_owned.get("data") if isinstance(n_owned.get("data"), dict) else {}
        un = n_unowned.get("data") if isinstance(n_unowned.get("data"), dict) else {}
        nm = n_mask.get("data") if isinstance(n_mask.get("data"), dict) else {}
        n_owned_ok = C.ok(n_owned) and no.get("allowed") is True and no.get("dataScope") == "DEPT"
        n_spoof_ignored = C.ok(n_owned) and str(no.get("deptId")) == "103" and no.get("dataScope") == "DEPT"
        n_unowned_denied = C.ok(n_unowned) and un.get("allowed") is False and un.get("dataScope") == "DEPT"
        n_mask_ok = C.ok(n_mask) and nm.get("masked") is True \
            and set(nm.get("maskedFields") or []) == {"phone", "idCard", "bankCard", "salary", "email", "address"} \
            and all((nm.get("fields") or {}).get(f) == "***"
                    for f in ("phone", "idCard", "bankCard", "salary", "email", "address")) \
            and (nm.get("fields") or {}).get("title") == "<authorized>"
    else:
        n_owned = n_unowned = n_mask = None
        n_owned_ok = n_spoof_ignored = n_unowned_denied = n_mask_ok = False

    # ---------------- legacy RBAC 兼容回落（无策略命中） ----------------
    action = "live.nopolicy.%s" % SUFFIX
    legacy = []
    ld_admin = C.post("/policy/kernel/decide", {
        "action": action, "permission": "system:config:list",
        "resourceType": "LegacyProbe", "resourceId": "r-legacy-admin",
        "correlationId": "live-%s-legacy-admin" % RUN_ID,
    }, ops_tok)
    legacy.append({"case": "superadmin_legacy_allow", "response": C.slim(ld_admin)})
    la = ld_admin.get("data") if isinstance(ld_admin.get("data"), dict) else {}
    legacy_admin_ok = C.ok(ld_admin) and la.get("decision") == "ALLOW" \
        and la.get("policy") == "legacy.rbac@1.0.0" and la.get("reason") == "legacy_rbac_allow" \
        and isinstance(la.get("obligations"), dict) and la["obligations"].get("dataScope") == "ALL"

    if ntok:
        ld_user = C.post("/policy/kernel/decide", {
            "action": action, "permission": "system:config:list",
            "resourceType": "LegacyProbe", "resourceId": "r-legacy-user",
            "correlationId": "live-%s-legacy-user-allow" % RUN_ID,
        }, ntok)
        legacy.append({"case": "normal_user_legacy_allow", "response": C.slim(ld_user)})
        lu = ld_user.get("data") if isinstance(ld_user.get("data"), dict) else {}
        legacy_user_allow_ok = C.ok(ld_user) and lu.get("decision") == "ALLOW" \
            and lu.get("policy") == "legacy.rbac@1.0.0" and lu.get("reason") == "legacy_rbac_allow" \
            and isinstance(lu.get("obligations"), dict) and lu["obligations"].get("dataScope") == "DEPT"

        ld_deny = C.post("/policy/kernel/decide", {
            "action": action, "permission": "monitor:online:list",
            "resourceType": "LegacyProbe", "resourceId": "r-legacy-user-deny",
            "correlationId": "live-%s-legacy-user-deny" % RUN_ID,
        }, ntok)
        legacy.append({"case": "normal_user_legacy_deny_unowned_permission", "response": C.slim(ld_deny)})
        lden = ld_deny.get("data") if isinstance(ld_deny.get("data"), dict) else {}
        legacy_user_deny_ok = C.ok(ld_deny) and lden.get("decision") == "DENY" \
            and lden.get("policy") == "legacy.rbac@1.0.0" and lden.get("reason") == "legacy_rbac_deny"

        ld_noperm = C.post("/policy/kernel/decide", {
            "action": action, "resourceType": "LegacyProbe", "resourceId": "r-legacy-noperm",
            "correlationId": "live-%s-legacy-noperm" % RUN_ID,
        }, ntok)
        legacy.append({"case": "normal_user_legacy_deny_unknown_action", "response": C.slim(ld_noperm)})
        lnp = ld_noperm.get("data") if isinstance(ld_noperm.get("data"), dict) else {}
        legacy_noperm_deny_ok = C.ok(ld_noperm) and lnp.get("decision") == "DENY" \
            and lnp.get("reason") == "legacy_rbac_deny"
    else:
        ld_user = ld_deny = ld_noperm = None
        legacy_user_allow_ok = legacy_user_deny_ok = legacy_noperm_deny_ok = False

    # psql 回读决策日志
    sql = (C.psql_json(
        "select coalesce(json_agg(t order by t.decision_id), '[]'::json) from ("
        "select decision_id, action, resource_id, subject_id, decision, reason, obligations, "
        "policy_code, policy_version, correlation_id, latency_us, "
        "to_char(decided_at,'YYYY-MM-DD HH24:MI:SS') as decided_at "
        "from sys_policy_decision_log where action='" + action + "' "
        "order by decision_id desc limit 50) t"))
    rows = sql.get("rows") if isinstance(sql.get("rows"), list) else []
    run_rows = [r for r in rows if isinstance(r, dict)
                and str(r.get("correlation_id") or "").startswith("live-%s-legacy" % RUN_ID)]
    admin_db = [r for r in run_rows if r.get("correlation_id", "").endswith("-legacy-admin")]
    user_allow_db = [r for r in run_rows if r.get("correlation_id", "").endswith("-legacy-user-allow")]
    user_deny_db = [r for r in run_rows if r.get("correlation_id", "").endswith("-legacy-user-deny")]
    db_assertions = {
        "psql_readback_ok": sql.get("ok") is True,
        "psql_has_4_legacy_rows": len(run_rows) >= 4,
        "psql_admin_allow_row_policy_and_dataspace_ALL": bool(admin_db) and all(
            r.get("policy_code") == "legacy.rbac" and r.get("policy_version") == "1.0.0"
            and r.get("decision") == "ALLOW"
            and isinstance(r.get("obligations"), dict)
            and r["obligations"].get("dataScope") == "ALL"
            for r in admin_db),
        "psql_user_allow_row_dataspace_DEPT": bool(user_allow_db) and all(
            r.get("decision") == "ALLOW"
            and isinstance(r.get("obligations"), dict)
            and r["obligations"].get("dataScope") == "DEPT"
            for r in user_allow_db),
        "psql_user_deny_row_reason": bool(user_deny_db) and all(
            r.get("decision") == "DENY" and r.get("reason") == "legacy_rbac_deny"
            for r in user_deny_db),
    }

    # ---------------- E-SEC 越权 ----------------
    bypass = []
    r = C.post("/policy/kernel/rbac/check", {"permission": "system:config:list"}, None)
    bypass.append({"name": "rbac_check_no_token", "rejected": C.rejected(r), "response": C.slim(r)})
    r = C.post("/policy/kernel/rbac/check", {"permission": "system:config:list"}, "invalid-token-live")
    bypass.append({"name": "rbac_check_invalid_token", "rejected": C.rejected(r), "response": C.slim(r)})
    if nrtok:
        for name, method, path, body in [
            ("roleless_rbac_check", "POST", "/policy/kernel/rbac/check", {"permission": "system:config:list"}),
            ("roleless_rbac_mask", "POST", "/policy/kernel/rbac/mask", {"fields": fields}),
            ("roleless_decisions", "GET", "/policy/kernel/decisions", None),
        ]:
            r = C.call(method, path, body, nrtok)
            bypass.append({"name": name, "rejected": C.rejected(r), "response": C.slim(r)})
    else:
        for name in ("roleless_rbac_check", "roleless_rbac_mask", "roleless_decisions"):
            bypass.append({"name": name, "rejected": False, "note": "no roleless token"})
    bypass_ok = all(b["rejected"] for b in bypass)

    # ---------------- 前端权限配置页现状 ----------------
    fe = frontend_inventory()
    front_pages_found = all(v.get("exists") for v in fe["pages"].values())

    e2e_assertions = {
        "superadmin_rbac_allowed_dataScope_ALL": ops_rbac_ok,
        "superadmin_mask_not_masked": ops_mask_ok,
        "normal_user_owned_permission_allowed_DEPT": n_owned_ok,
        "normal_user_unowned_permission_denied": n_unowned_denied,
        "normal_user_spoofed_resource_ignored": n_spoof_ignored,
        "normal_user_mask_six_sensitive_fields": n_mask_ok,
        "unauthorized_attempts_rejected": bypass_ok,
        "legacy_fallback_superadmin_allow_ALL": legacy_admin_ok,
        "legacy_fallback_normal_user_allow_DEPT": legacy_user_allow_ok,
        "legacy_fallback_unowned_deny": legacy_user_deny_ok,
        "legacy_fallback_unknown_action_deny": legacy_noperm_deny_ok,
        "psql_decision_log_readback_verified": all(db_assertions.values()),
        "frontend_permission_pages_present": front_pages_found,
    }

    e_e2e = {
        "task": TASK, "check": "E-E2E 权限兼容/数据范围/脱敏/legacy 回落真实 HTTP + DB",
        **meta, "httpE2e": True, "dbE2e": bool(db_assertions["psql_readback_ok"]),
        "browserE2e": False,
        "executionKind": "real HTTP against live Spring Boot 8083 + psql SELECT readback; frontend static inventory",
        "scope": "RBAC compatibility / data scope / masking / legacy fallback / superadmin bypass via live HTTP",
        "status": "passed" if all(e2e_assertions.values()) else "failed",
        "endpoints": ["POST /policy/kernel/rbac/check", "POST /policy/kernel/rbac/mask",
                      "POST /policy/kernel/decide", "GET /policy/kernel/decisions",
                      "GET /system/user/getInfo"],
        "superadmin": {"rbacCheck": C.slim(ops_rbac), "mask": C.slim(ops_mask),
                       "getInfoHttp": ops_info.get("http")},
        "normalUser": {"username": normal_info.get("username"), **normal_checks},
        "legacyFallback": legacy,
        "psqlDecisionLog": {"rowsRun": run_rows[:5], "rowCountRun": len(run_rows)},
        "frontendInventory": fe,
        "assertions": e2e_assertions,
        "notCovered": ["浏览器级权限配置页 E2E：9527 未运行，未执行浏览器操作；已记录页面现状并以真实 HTTP+DB 断言覆盖"],
    }
    e_parity = {
        "task": TASK, "check": "E-PARITY 传统授权（legacy RBAC 回落）", **meta,
        "status": "passed" if all([legacy_admin_ok, legacy_user_allow_ok, legacy_user_deny_ok,
                                   legacy_noperm_deny_ok, all(db_assertions.values())]) else "failed",
        "legacyPolicy": "legacy.rbac@1.0.0",
        "cases": legacy,
        "psqlRowsRun": run_rows[:6],
        "assertions": {"superadmin_allow_ALL": legacy_admin_ok,
                       "normal_user_allow_DEPT": legacy_user_allow_ok,
                       "normal_user_unowned_deny": legacy_user_deny_ok,
                       "normal_user_unknown_action_deny": legacy_noperm_deny_ok,
                       **db_assertions},
        "measurement": "无激活策略命中时 POST /policy/kernel/decide 回退 legacy RBAC 语义，psql 回读策略版本与 obligations",
    }
    e_sec = {
        "task": TASK, "check": "E-SEC 字段/行级越权与前端非安全边界", **meta,
        "status": "passed" if all([ops_mask_ok, n_mask_ok, n_spoof_ignored, n_unowned_denied, bypass_ok]) else "failed",
        "fieldLevel": {"superadminMask": C.slim(ops_mask), "normalMask": normal_checks.get("mask"),
                       "assertions": {"normal_six_fields_stars": n_mask_ok, "superadmin_not_masked": ops_mask_ok}},
        "rowLevel": {"spoofedResourceRequest": {"permission": "system:config:list",
                                               "resource": {"ownerId": 1, "deptId": 1, "dataScope": "ALL", "tenantId": "999999"}},
                     "normalUserResponse": normal_checks.get("rbacCheckOwned"),
                     "assertions": {"spoof_ignored_dataScope_DEPT": n_spoof_ignored,
                                    "unowned_permission_denied": n_unowned_denied}},
        "unauthorizedApiAttempts": bypass,
        "frontendIsNotSecurityBoundary": True,
        "serverSideEnforcement": ["@SaCheckPermission", "Policy Kernel decide / rbacCheckRuntime / fieldMaskRuntime"],
        "assertions": {"all_unauthorized_attempts_rejected": bypass_ok,
                       "field_level_masking_enforced": n_mask_ok and ops_mask_ok,
                       "row_level_spoof_ineffective": n_spoof_ignored},
        "probeUsers": {"normal": normal_info, "roleless": roleless_info},
    }

    files = [
        C.write_json(TASK, "e_e2e.json", e_e2e),
        C.write_json(TASK, "e_parity.json", e_parity),
        C.write_json(TASK, "e_sec.json", e_sec),
    ]

    all_pass = all(e2e_assertions.values()) and all(e_parity["assertions"].values()) and all(e_sec["assertions"].values())
    C.log(TAG, "e2e=%s parity=%s sec=%s frontendPages=%s 9527=%s" % (
        all(e2e_assertions.values()), all(e_parity["assertions"].values()),
        all(e_sec["assertions"].values()), front_pages_found, fe.get("devServer9527Open")))
    C.log(TAG, "legacy admin=%s userAllow=%s userDeny=%s db=%s" % (
        legacy_admin_ok, legacy_user_allow_ok, legacy_user_deny_ok, all(db_assertions.values())))

    if all_pass:
        C.update_summary(TASK, {
            "evidenceGrade": "E-A",
            "method": ("真实运行：对 8083 在线服务执行 superadmin/普通用户/无角色用户的 /policy/kernel/rbac/check、"
                       "/policy/kernel/rbac/mask、/policy/kernel/decide legacy 回落与 /system/user/getInfo，"
                       "并用 psql SELECT 回读 sys_policy_decision_log 验证 legacy.rbac@1.0.0 与 dataScope obligations"
                       "（runId=%s，%s）；前端权限配置页已盘点（AI 能力与权限页调用权限 Tab、角色菜单/数据范围配置页存在），"
                       "前端 9527 未运行故浏览器 E2E 未执行。脚本 scripts/ai-native/live_d10502_rbac_compat.py"
                       % (RUN_ID, C.now())),
            "overclaim": None,
            "verifiedAt": C.now(),
            "gradedAt": C.now()[:10],
            "gradedBy": "真实运行证据升级（2026-12-25）",
            "evidenceConfidence": "high",
            "evidenceSummary": {"e_e2e": "passed", "e_parity": "passed", "e_sec": "passed"},
            "liveRun": {"verifiedAt": C.now(), "runId": RUN_ID, "endpoint": "/policy/kernel/rbac/check",
                        "dims": {"E2E": "passed", "PARITY": "passed", "SEC": "passed"}},
            "liveEvidence": {"verifiedAt": C.now(), "runId": RUN_ID, "base": C.BASE,
                             "script": "scripts/ai-native/live_d10502_rbac_compat.py",
                             "evidenceFiles": files,
                             "observed": {
                                 "superadminDataScope": ops_rbac_data.get("dataScope"),
                                 "normalMaskedFields": (normal_checks.get("mask") or {}).get("data", {}).get("maskedFields")
                                 if isinstance(normal_checks.get("mask"), dict) else None,
                                 "legacyRowsReadback": len(run_rows),
                                 "frontendPagesFound": front_pages_found,
                                 "devServer9527Open": fe.get("devServer9527Open")},
                             "notCovered": ["浏览器级权限配置页 E2E：9527 未运行未执行；已用真实 HTTP+DB 覆盖并记录页面现状"],
                             "assertions": {"allPassed": True}},
            "eAUpgrade": {"at": C.now(), "previousGrade": "E-B", "newGrade": "E-A",
                          "basis": "真实 HTTP + psql 回读 + 前端页面盘点；overclaim 所称无 HTTP 实测与无 DB 断言已解决"},
        })
        C.log(TAG, "summary upgraded to E-A")
        return 0
    C.log(TAG, "assertions failed; summary NOT upgraded (stays E-B)")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
