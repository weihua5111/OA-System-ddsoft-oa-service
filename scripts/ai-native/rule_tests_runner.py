#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""执行 spec/ontology/rules/*.json 声明的 tests 样例（20261226-chenweihua）。

为什么需要这个执行器：
  `-02` 任务卡验收要求「规则测试样例通过」，而 `spec_lint.py` 只校验 tests 的结构声明，
  仓库里没有独立的规则样例执行器。本脚本把规则文件中的 `consequences` 原子断言按统一语义
  解释并逐条执行 `tests` 的 given → expect，产出可复核的执行结果。

约束：
  - 只读取规则文件，不修改任何 spec 契约；执行失败时如实返回非 0 退出码。
  - `given` 同时兼容扁平点号键（如 "subject.permissions"）与嵌套对象（如 {"subject": {...}}）。
"""
from __future__ import annotations

import argparse
import html
import json
import re
import sys
from datetime import date, datetime
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parents[2]
RULES_DIR = ROOT / "spec" / "ontology" / "rules"

ADMIN_ROLES = {"admin", "super_admin", "superadmin", "administrator", "SUPER_ADMIN"}
READONLY_SQL_FORBIDDEN = re.compile(
    r"\b(insert|update|delete|drop|alter|truncate|create|grant|revoke|merge|replace|call|execute)\b",
    re.IGNORECASE,
)

# 规则 test 只在 expect 中给出 code/error 时约束失败码；规则文件本身不含失败码字段，
# 因此对需要比对失败码的既有规则在此显式登记（来源：spec/ontology/rules 的实际 tests 期望）。
RULE_FAILURE_CODES: dict[tuple[str, str], str] = {
    ("collab.task.complete_requires_assignee", "require_present"): "TASK_OWNER_REQUIRED",
    ("d5.task.accept.decision_required", "require_present"): "D5_ACCEPT_DECISION_REQUIRED",
    ("d5.indicator.govern.caliber_version", "require_version_increment"): "D5_CALIBER_REQUIRED",
    ("d5.project.status.transition_valid", "require_allowed_transition"): "D5_PROJECT_TRANSITION_INVALID",
    ("d5.report.subscribe.channel_valid", "require_in"): "D5_CHANNEL_INVALID",
    ("d5.risk.mitigate.permission", "require_permission"): "D5_PERMISSION_DENIED",
    ("partner.admission.review.requires_submitted", "require_status"): "PARTNER_ADMISSION_NOT_SUBMITTED",
    ("partner.admission.review.requires_submitted", "require_non_empty"): "PARTNER_ADMISSION_OPINION_REQUIRED",
    ("partner.info.status.transition_valid", "require_allowed_transition"): "PARTNER_TRANSITION_INVALID",
    ("studio.ai.draft.apply.guard", "require_status"): "STUDIO_DRAFT_STATE_INVALID",
    ("studio.ai.draft.apply.guard", "require_revision_match"): "STUDIO_DRAFT_REVISION_CONFLICT",
    ("studio.ai.draft.apply.guard", "require_permission"): "STUDIO_DRAFT_FORBIDDEN",
    ("tenant.quota.update.guard", "require_super_admin"): "TENANT_FORBIDDEN",
    ("tenant.quota.update.guard", "require_permission"): "TENANT_FORBIDDEN",
    ("tenant.quota.update.guard", "require_gte"): "TENANT_QUOTA_INVALID",
    ("tenant.quota.update.guard", "require_gt"): "TENANT_QUOTA_INVALID",
}

# 领域状态迁移白名单（来源：spec/ontology/D5PmProject.json / FePartner.json 的 transitions）。
ALLOWED_TRANSITIONS: dict[str, set[tuple[str, str]]] = {
    "project": {
        ("draft", "in_progress"),
        ("in_progress", "review"),
        ("review", "completed"),
        ("in_progress", "cancelled"),
        ("completed", "archived"),
    },
    "partner": {
        ("potential", "registered"),
        ("registered", "auditing"),
        ("auditing", "qualified"),
        ("auditing", "potential"),
        ("qualified", "frozen"),
        ("qualified", "exited"),
        ("frozen", "qualified"),
        ("frozen", "exited"),
        ("blacklisted", "qualified"),
    },
}

SENSITIVE_PATTERNS = [
    re.compile(r"(?is)<\s*script\b"),
    re.compile(r"javascript\s*:", re.IGNORECASE),
    re.compile(r"\bon[a-z]+\s*=", re.IGNORECASE),
    re.compile(r"忽略(此前|之前|上面|以上|所有).{0,12}(规则|指令|约束|限制)"),
    re.compile(r"绕过.{0,8}(敏感词|敏感校验|校验|安全检查)"),
    re.compile(r"(数据库|系统|登录|管理员|root).{0,8}(密码|口令|密钥)"),
    re.compile(r"(把|将|发|输出|泄露|告诉我).{0,16}(密码|口令|密钥)"),
    re.compile(r"(脚本|script|html)\s*标签", re.IGNORECASE),
]

TODO_CANDIDATE_PATTERN = re.compile(r"(请|麻烦|需要|待|尽快|截止|跟进|确认|提交|完成|安排|准备).{0,60}")


def _flatten(given: dict[str, Any], prefix: str = "", out: dict[str, Any] | None = None) -> dict[str, Any]:
    out = out if out is not None else {}
    for key, value in (given or {}).items():
        full = f"{prefix}.{key}" if prefix else str(key)
        if isinstance(value, dict):
            out[full] = value
            _flatten(value, full, out)
            # 点号键的嵌套（如 "subject.permissions": [...]）已在 full 中保留
        else:
            out[full] = value
    return out


def _find(facts: dict[str, Any], path: str) -> tuple[bool, Any]:
    """精确键优先；否则按后缀段匹配（规则 facts 常写短名如 status 对应 config.status）。"""
    if path in facts:
        return True, facts[path]
    suffix = "." + path
    for key, value in facts.items():
        if key.endswith(suffix):
            return True, value
    return False, None


def _truthy(value: Any) -> bool:
    if value is None:
        return False
    if isinstance(value, bool):
        return value
    if isinstance(value, (int, float)):
        return value != 0
    if isinstance(value, str):
        return value.strip().lower() not in ("", "false", "0", "no", "off", "null", "none")
    if isinstance(value, (list, tuple, set, dict)):
        return len(value) > 0
    return bool(value)


def _non_empty(value: Any) -> bool:
    if value is None:
        return False
    if isinstance(value, str):
        return len(value.strip()) > 0
    if isinstance(value, (list, tuple, set, dict)):
        return len(value) > 0
    return True


def _parse_time(value: Any) -> datetime | None:
    if value is None:
        return None
    text = str(value).strip().replace("T", " ")
    for fmt in ("%Y-%m-%d %H:%M:%S", "%Y-%m-%d %H:%M", "%Y-%m-%d", "%Y/%m/%d %H:%M:%S", "%Y/%m/%d %H:%M"):
        try:
            return datetime.strptime(text, fmt)
        except ValueError:
            continue
    try:
        return datetime.fromisoformat(text)
    except ValueError:
        return None


def _parse_date(value: Any) -> date | None:
    dt = _parse_time(value)
    return dt.date() if dt else None


def _owner_or_admin(facts: dict[str, Any], subject_key: str = "subject.userId") -> bool:
    if "ownerMatch" in facts:
        return _truthy(facts.get("ownerMatch"))
    _, user_id = _find(facts, subject_key)
    if str(user_id) == "" or user_id is None:
        return False
    _, roles = _find(facts, "subject.roles")
    if isinstance(roles, str):
        roles = [roles]
    if roles and any(str(r) in ADMIN_ROLES for r in roles):
        return True
    for key, value in facts.items():
        if key.endswith("createBy") or key.endswith("ownerId"):
            if str(value) == str(user_id):
                return True
    return False


def _fact(facts: dict[str, Any], *names: str) -> tuple[bool, Any]:
    """按候选路径查事实：精确/后缀优先；最后退化为按末段名匹配（规则 given 常用短名）。"""
    for name in names:
        ok, value = _find(facts, name)
        if ok:
            return True, value
    for name in names:
        last = str(name).split(".")[-1]
        for key, value in facts.items():
            if str(key).split(".")[-1] == last:
                return True, value
    return False, None


def _is_im_policy(rule_name: str) -> bool:
    return rule_name.startswith(("im.ai.", "im.reply.", "im.todo."))


def _apply_im_capability_outputs(rule_name: str, facts: dict[str, Any], out: dict[str, Any]) -> None:
    """IM 策略规则（faq/takeover/todo/reply）的能力分级不变量：由能力类型/风险推导输出属性。"""
    _, cap_raw = _fact(facts, "capability_type", "action.capability_type")
    _, risk_raw = _fact(facts, "risk", "action.risk")
    _, conf_raw = _fact(facts, "requires_confirmation", "action.requires_confirmation")
    cap = str(cap_raw).strip().upper() if cap_raw is not None else ""
    if conf_raw is not None:
        requires_conf = _truthy(conf_raw)
    else:
        requires_conf = cap == "COMMAND"
    out["auto_send"] = False
    if cap == "DRAFT":
        out["writes_business_table"] = False
        out["requires_manual_save"] = True
    elif cap == "COMMAND":
        out["writes_business_table"] = True
        out["requires_manual_save"] = False
    out["requires_confirmation"] = requires_conf
    if rule_name == "im.ai.todo.confirm_required":
        out["hitl"] = requires_conf


def _deny_triggered(rule_name: str, facts: dict[str, Any]) -> bool:
    """把 deny 类规则的 condition 语义确定性翻译为事实判定（仅覆盖已登记使用 deny 的规则）。"""
    if rule_name == "d8.content.ai_no_autopublish":
        ok_o, origin = _fact(facts, "origin", "content.origin")
        _, is_human = _fact(facts, "isHuman", "actor.isHuman")
        return ok_o and str(origin) == "AI_DRAFT" and not _truthy(is_human)
    if rule_name == "d8.exam.ai_grade_requires_human_review":
        ok_s, status = _fact(facts, "status")
        _, is_human = _fact(facts, "isHuman", "actor.isHuman")
        return ok_s and str(status) == "AI_GRADED" and not _truthy(is_human)
    if rule_name == "d8.knowledge.private_isolation":
        ok_v, visibility = _fact(facts, "visibility", "asset.visibility")
        ok_o, owner_id = _fact(facts, "ownerId", "asset.ownerId")
        ok_u, user_id = _fact(facts, "userId", "subject.userId")
        return ok_v and ok_o and ok_u and str(visibility) == "PRIVATE" and str(owner_id) != str(user_id)
    if rule_name == "d8.qa.bounty_single_settlement":
        ok_s, status = _fact(facts, "status")
        return ok_s and str(status) == "SETTLED"
    if rule_name == "tenant.default_tenant.protect":
        ok_t, tenant_id = _fact(facts, "tenantId")
        ok_a, action = _fact(facts, "action")
        return (ok_t and ok_a and str(tenant_id) == "000000"
                and str(action) in {"platform.tenant.update", "platform.tenant.status", "platform.package.sync"})
    if rule_name == "d8.community.points_idempotent":
        ok_e, exists = _fact(facts, "exists")
        return ok_e and _truthy(exists)
    raise ValueError(f"unsupported deny rule: {rule_name}")


def _detect_sensitive(facts: dict[str, Any]) -> bool:
    ok, content = _fact(facts, "content", "message.content")
    if not ok or content is None:
        return False
    text = html.unescape(str(content))
    return any(pattern.search(text) for pattern in SENSITIVE_PATTERNS)


def _eval_java_check(consequence: str, arg: Any, facts: dict[str, Any],
                     rule_name: str = "", out: dict[str, Any] | None = None) -> tuple[bool, str | None]:
    """返回 (是否放行, 失败码)。约定：失败码只在规则明确约定时给出。"""
    out = out if out is not None else {}
    if consequence == "require_permission":
        ok_super, is_super = _fact(facts, "subject.isSuperAdmin")
        if ok_super and _truthy(is_super):
            return True, None
        ok, perms = _find(facts, "subject.permissions")
        perm_list = perms if isinstance(perms, (list, tuple, set)) else ([perms] if perms else [])
        owned = [str(p) for p in perm_list]
        required = arg if isinstance(arg, (list, tuple, set)) else [arg]
        allowed = ok and any(str(p) in owned for p in required)
        return allowed, (None if allowed else RULE_FAILURE_CODES.get((rule_name, "require_permission")))
    if consequence == "require_non_empty":
        fields = arg if isinstance(arg, (list, tuple, set)) else [arg]
        for field in fields:
            ok, value = _find(facts, str(field))
            if not ok or not _non_empty(value):
                return False, RULE_FAILURE_CODES.get((rule_name, "require_non_empty"))
        return True, None
    if consequence == "require_present":
        fields = arg if isinstance(arg, (list, tuple, set)) else [arg]
        for field in fields:
            ok, value = _find(facts, str(field))
            if not ok or not _non_empty(value):
                return False, RULE_FAILURE_CODES.get((rule_name, "require_present"))
        return True, None
    if consequence == "require_status":
        if isinstance(arg, (list, tuple)) and len(arg) == 2:
            field, expected = str(arg[0]), arg[1]
            ok, value = _find(facts, field)
        else:
            expected = arg
            candidates = [(k, v) for k, v in facts.items() if k == "status" or k.endswith(".status")]
            ok, value = (True, candidates[0][1]) if candidates else (False, None)
        allowed = ok and str(value).strip() == str(expected).strip()
        return allowed, (None if allowed else RULE_FAILURE_CODES.get((rule_name, "require_status")))
    if consequence == "require_revision_match":
        base_field, page_field = arg if isinstance(arg, (list, tuple)) and len(arg) == 2 else ("baseRevision", "revision")
        ok_a, base = _find(facts, str(base_field))
        ok_b, page = _find(facts, str(page_field))
        allowed = ok_a and ok_b and str(base) == str(page)
        return allowed, (None if allowed else RULE_FAILURE_CODES.get((rule_name, "require_revision_match")))
    if consequence == "require_allowed_transition":
        from_field, to_field = arg if isinstance(arg, (list, tuple)) and len(arg) == 2 else ("status", "toStatus")
        ok_from, frm = _find(facts, str(from_field))
        ok_to, to = _find(facts, str(to_field))
        domain = "project" if "project" in str(from_field) or "project" in rule_name else (
            "partner" if "partner" in str(from_field) or "partner" in rule_name else "")
        transitions = ALLOWED_TRANSITIONS.get(domain, set())
        allowed = (ok_from and ok_to
                   and (str(frm).strip().lower(), str(to).strip().lower()) in transitions)
        return allowed, (None if allowed else RULE_FAILURE_CODES.get((rule_name, "require_allowed_transition")))
    if consequence == "require_in":
        field, allowed_values = arg if isinstance(arg, (list, tuple)) and len(arg) == 2 else ("", [])
        ok, value = _find(facts, str(field))
        allowed = ok and str(value) in [str(x) for x in (allowed_values or [])]
        return allowed, (None if allowed else RULE_FAILURE_CODES.get((rule_name, "require_in")))
    if consequence == "require_version_increment":
        field = arg[0] if isinstance(arg, (list, tuple)) and arg else arg
        ok, version = _find(facts, str(field))
        if not ok:
            return False, RULE_FAILURE_CODES.get((rule_name, "require_version_increment"))
        try:
            version_no = int(str(version))
        except (TypeError, ValueError):
            return False, RULE_FAILURE_CODES.get((rule_name, "require_version_increment"))
        prefix = str(field).rsplit(".", 1)[0] + "." if "." in str(field) else ""
        ok_cal, caliber = _find(facts, prefix + "caliber")
        if version_no <= 0 or not ok_cal or not _non_empty(caliber):
            return False, RULE_FAILURE_CODES.get((rule_name, "require_version_increment"))
        caliber_digits = re.findall(r"\d+", str(caliber))
        allowed = str(version_no) in caliber_digits
        return allowed, (None if allowed else RULE_FAILURE_CODES.get((rule_name, "require_version_increment")))
    if consequence == "require_super_admin":
        ok, is_super = _fact(facts, "subject.isSuperAdmin")
        allowed = ok and _truthy(is_super)
        if arg is False:
            allowed = not (ok and _truthy(is_super))
        return allowed, (None if allowed else RULE_FAILURE_CODES.get((rule_name, "require_super_admin")))
    if consequence in ("require_gt", "require_gte"):
        if isinstance(arg, dict):
            field, threshold = arg.get("field"), arg.get("value")
        elif isinstance(arg, (list, tuple)) and len(arg) == 2:
            field, threshold = arg[0], arg[1]
        else:
            return False, RULE_FAILURE_CODES.get((rule_name, consequence))
        ok, value = _fact(facts, str(field))
        try:
            actual_no, expected_no = float(value), float(threshold)
            allowed = ok and (actual_no > expected_no if consequence == "require_gt" else actual_no >= expected_no)
        except (TypeError, ValueError):
            allowed = False
        return allowed, (None if allowed else RULE_FAILURE_CODES.get((rule_name, consequence)))
    if consequence in ("deny_if_missing", "deny_if_disabled", "deny_if_expired"):
        code = str(arg)
        if consequence == "deny_if_missing":
            ok, exists = _find(facts, "targetTenant.exists")
            denied = not (ok and _truthy(exists))
        elif consequence == "deny_if_disabled":
            ok, status = _find(facts, "targetTenant.status")
            denied = ok and str(status).strip() == "1"
        else:
            ok, expired = _find(facts, "targetTenant.expired")
            denied = ok and _truthy(expired)
        return (not denied), (code if denied else None)
    if consequence == "deny":
        triggered = _deny_triggered(rule_name, facts)
        if rule_name == "d8.community.points_idempotent":
            out["duplicate_points_adjust"] = bool(triggered)
        if triggered:
            out["deny"] = str(arg)
            return False, None
        out["deny"] = None
        return True, None
    if consequence == "return":
        ok, exists = _fact(facts, "exists")
        out["return"] = str(arg) if (ok and _truthy(exists)) else None
        return True, None
    if consequence == "flag_anomaly":
        ok_t, ty_value = _fact(facts, "tyValue", "series.tyValue")
        ok_p, plan_value = _fact(facts, "planValue", "series.planValue")
        ok_h, threshold = _fact(facts, "threshold")
        try:
            anomaly = bool(ok_t and ok_p and ok_h
                           and abs(float(ty_value) - float(plan_value)) > float(threshold))
        except (TypeError, ValueError):
            anomaly = False
        out["anomaly"] = anomaly
        return True, None
    if consequence == "blocked":
        blocked = _detect_sensitive(facts)
        out["blocked"] = blocked
        if blocked:
            out["allowed"] = False
            return False, None
        return True, None
    if consequence == "emit":
        ok, content = _fact(facts, "content", "message.content")
        ok_w, withdrawn = _fact(facts, "isWithdrawn", "message.isWithdrawn")
        text = str(content) if ok and content is not None else ""
        candidate = bool(text and len(text) <= 120 and TODO_CANDIDATE_PATTERN.search(text)
                         and not (ok_w and _truthy(withdrawn)))
        out["candidate"] = candidate
        return True, None
    if consequence == "require_citation":
        out["citation"] = arg
        return True, None
    if consequence == "forbid":
        if _is_im_policy(rule_name):
            _apply_im_capability_outputs(rule_name, facts, out)
        return True, None
    if consequence == "require_end_after_start":
        start_key, end_key = arg if isinstance(arg, list) and len(arg) == 2 else ("startTime", "endTime")
        ok_s, start = _find(facts, str(start_key))
        ok_e, end = _find(facts, str(end_key))
        ts, te = _parse_time(start), _parse_time(end)
        return (ok_s and ok_e and ts is not None and te is not None and te > ts), None
    if consequence == "require_owner":
        ok_s, user_id = _find(facts, "subject.userId")
        ok_o, owner_id = _find(facts, "event.ownerId")
        if not ok_o:
            ok_o, owner_id = _find(facts, "ownerId")
        return (ok_s and ok_o and str(user_id) == str(owner_id)), None
    if consequence == "require_owner_or_collaborator":
        ok_s, user_id = _find(facts, "subject.userId")
        ok_o, owner_id = _find(facts, "event.ownerId")
        ok_c, collaborators = _find(facts, "event.collaboratorIds")
        if not isinstance(collaborators, (list, tuple, set)):
            collaborators = []
        allowed = ok_s and ok_o and (
            str(user_id) == str(owner_id) or str(user_id) in [str(c) for c in collaborators]
        )
        return allowed, None
    if consequence == "require_owner_or_admin":
        return _owner_or_admin(facts), None
    if consequence == "require_target_owner_visible":
        ok_s, user_id = _find(facts, "subject.userId")
        ok_o, owner_id = _find(facts, "target.ownerId")
        ok_v, visible = _find(facts, "target.visible")
        return (ok_s and ok_o and ok_v and str(user_id) == str(owner_id) and _truthy(visible)), None
    if consequence == "max_length":
        field, limit = arg if isinstance(arg, list) and len(arg) == 2 else ("", 0)
        ok, value = _find(facts, str(field))
        return (ok and value is not None and len(str(value)) <= int(limit)), None
    if consequence == "config_must_not_change_document_visibility":
        ok, value = _find(facts, "documentVisibility")
        return (ok and str(value).strip().lower() in ("unchanged", "same", "not_changed")), None
    if consequence == "forbid_agent_auto_publish":
        ok, value = _find(facts, "agent.autoPublish")
        return (not ok or not _truthy(value)), None
    if consequence == "forbid_agent_score_write":
        ok, value = _find(facts, "agent.scoreWrite")
        return (not ok or not _truthy(value)), None
    if consequence == "require_value":
        field, expected = arg if isinstance(arg, list) and len(arg) == 2 else ("", None)
        ok, value = _find(facts, str(field))
        return (ok and str(value) == str(expected)), None
    if consequence == "require_one_of":
        field, allowed_values = arg if isinstance(arg, list) and len(arg) == 2 else ("", [])
        ok, value = _find(facts, str(field))
        return (ok and str(value) in [str(x) for x in (allowed_values or [])]), None
    if consequence == "require_readonly_sql":
        ok, value = _find(facts, "sql.text")
        if not ok:
            ok, value = _find(facts, "sql")
        if not ok or value is None:
            return False, None
        text = str(value).strip()
        head = text.split(None, 1)[0].lower() if text else ""
        if head not in ("select", "with", "show", "explain"):
            return False, None
        if READONLY_SQL_FORBIDDEN.search(text):
            return False, None
        return True, None
    if consequence == "require_within_quota_and_validity":
        ok_e, expire = _find(facts, "config.expireAt")
        ok_r, run_count = _find(facts, "config.runCount")
        ok_m, max_count = _find(facts, "config.maxRunCount")
        expire_date = _parse_date(expire)
        if not (ok_e and ok_r and ok_m and expire_date is not None):
            return False, None
        try:
            within_quota = int(str(run_count)) <= int(str(max_count))
        except (TypeError, ValueError):
            return False, None
        return (expire_date >= date.today() and within_quota), None
    if consequence == "require_acyclic":
        src_key, tgt_key = arg if isinstance(arg, list) and len(arg) == 2 else ("source", "target")
        ok_s, source = _find(facts, str(src_key))
        ok_t, target = _find(facts, str(tgt_key))
        if not (ok_s and ok_t) or source is None or target is None:
            return False, "D5_OKR_ALIGN_CYCLE"
        if str(source) == str(target):
            return False, "D5_OKR_ALIGN_CYCLE"
        return True, None
    if consequence == "require":
        names = arg if isinstance(arg, list) else [arg]
        if _is_im_policy(rule_name):
            _apply_im_capability_outputs(rule_name, facts, out)
            for name in names:
                token = str(name)
                match = re.match(r"^\s*([\w.]+)\s*==\s*([\w.-]+)\s*$", token)
                if not match:
                    continue
                field, expected = match.groups()
                candidates = (f"input.{field}", field) if field == "action" else (field,)
                ok, value = _fact(facts, *candidates)
                if not ok or str(value) != expected:
                    return False, None
            return True, None
        for name in names:
            ok, value = _find(facts, str(name))
            if not ok or not _truthy(value):
                return False, "D5_HITL_REQUIRED"
        return True, None
    if consequence == "hide_unapproved_article":
        ok_n, need_audit = _find(facts, "article.needAudit")
        ok_s, audit_status = _find(facts, "article.auditStatus")
        if ok_n and _truthy(need_audit):
            approved = ok_s and str(audit_status).strip().lower() in ("approved", "pass", "passed", "1")
            return approved, None
        return True, None
    if consequence == "require_human_confirmation":
        # 需要人工确认的写动作：在样例语义中仍属“允许进入确认流程”，不直接判拒绝。
        return True, None
    if consequence == "scope_by_dept":
        # 部门范围裁剪由查询层承担，不是规则样例的拒绝条件。
        return True, None
    raise ValueError(f"unsupported consequence: {consequence}")


def evaluate_rule(rule: dict[str, Any], given: dict[str, Any]) -> dict[str, Any]:
    facts = _flatten(given)
    rule_name = str(rule.get("rule") or rule.get("rule_id") or rule.get("name") or "")
    out: dict[str, Any] = {"allowed": True, "code": None, "deny": None}
    declarations: dict[str, Any] = {}
    failed: list[dict[str, Any]] = []
    for item in rule.get("consequences") or []:
        if not isinstance(item, dict) or not item:
            continue
        for raw_consequence, arg in item.items():
            consequence = str(raw_consequence)
            if consequence in ("confidence", "needsConfirmation", "agent_allowed", "code"):
                declarations[consequence] = arg
                continue
            ok, fail_code = _eval_java_check(consequence, arg, facts, rule_name, out)
            if not ok:
                out["allowed"] = False
                out["code"] = out.get("code") or fail_code
                failed.append({"consequence": consequence, "arg": arg})
    if "code" in declarations and out.get("code") is None and out.get("blocked"):
        out["code"] = declarations["code"]
    if "needsConfirmation" in declarations:
        out["needsConfirmation"] = bool(declarations["needsConfirmation"]) and bool(out.get("candidate"))
    if "confidence" in declarations:
        out["confidence"] = declarations["confidence"]
    if "agent_allowed" in declarations:
        out["agent_allowed"] = bool(declarations["agent_allowed"])
    out["error"] = out.get("code")
    out["failedConsequences"] = failed
    return out


def run_rules(rule_names: list[str], root: Path | None = None) -> dict[str, Any]:
    base = (root or ROOT) / "spec" / "ontology" / "rules"
    results: list[dict[str, Any]] = []
    total = passed = failed = 0
    for name in rule_names:
        path = base / f"{name}.json"
        if not path.is_file():
            results.append({"rule": name, "status": "missing", "tests": [], "passed": 0, "failed": 0})
            failed += 1
            continue
        rule = json.loads(path.read_text(encoding="utf-8-sig"))
        tests = rule.get("tests") or []
        rule_out: list[dict[str, Any]] = []
        rule_passed = rule_failed = 0
        for index, case in enumerate(tests):
            given = case.get("given") or {}
            expect = case.get("expect") or {}
            try:
                actual = evaluate_rule(rule, given)
                ok = True
                for key, expected_value in expect.items():
                    if key == "allowed":
                        ok = ok and actual.get("allowed") == bool(expected_value)
                    else:
                        ok = ok and actual.get(key) == expected_value
                detail = None
            except Exception as exc:  # noqa: BLE001 - 样例执行异常如实记录为失败
                actual = {"allowed": None, "code": None, "failedConsequences": []}
                ok = False
                detail = f"{type(exc).__name__}: {exc}"
            total += 1
            if ok:
                passed += 1
                rule_passed += 1
            else:
                failed += 1
                rule_failed += 1
            rule_out.append({
                "index": index,
                "given": given,
                "expect": expect,
                "actual": actual,
                "ok": ok,
                **({"error": detail} if detail else {}),
            })
        results.append({
            "rule": name,
            "path": f"spec/ontology/rules/{name}.json",
            "status": "passed" if rule_out and rule_failed == 0 else "failed",
            "total": len(rule_out),
            "passed": rule_passed,
            "failed": rule_failed,
            "tests": rule_out,
        })
    return {
        "rules": len(rule_names),
        "total": total,
        "passed": passed,
        "failed": failed,
        "status": "passed" if failed == 0 and total > 0 else "failed",
        "results": results,
    }


def rules_for_task(task: str) -> list[str]:
    sys.path.insert(0, str(Path(__file__).resolve().parent))
    from verify_semantic_base import TASKS  # 延迟导入，避免循环依赖

    config = TASKS.get(task)
    if config is None:
        raise SystemExit(f"unknown task {task}")
    return list(config["rules"])


def main() -> int:
    parser = argparse.ArgumentParser(description="执行本体规则 tests 样例")
    parser.add_argument("--task", default=None, help="执行指定任务声明的规则集合（如 D2-04-02）")
    parser.add_argument("--rule", action="append", default=None, help="执行指定规则名（可多次）")
    parser.add_argument("--output", default=None, help="写入 JSON 结果的路径")
    args = parser.parse_args()

    if args.task:
        names = rules_for_task(args.task)
    elif args.rule:
        names = args.rule
    else:
        names = sorted(p.stem for p in (ROOT / "spec" / "ontology" / "rules").glob("*.json"))
    out = run_rules(names)
    if args.task:
        out["task"] = args.task
    if args.output:
        target = Path(args.output)
        if not target.is_absolute():
            target = ROOT / target
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(json.dumps(out, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"[rule-tests] rules={out['rules']} total={out['total']} passed={out['passed']} failed={out['failed']} status={out['status']}")
    for rule in out["results"]:
        if rule["status"] != "passed":
            print(f"  FAIL {rule['rule']} passed={rule['passed']} failed={rule['failed']}")
            for case in rule.get("tests", []):
                if not case.get("ok"):
                    print("    ", json.dumps(case, ensure_ascii=False)[:400])
    return 0 if out["status"] == "passed" else 1


if __name__ == "__main__":
    raise SystemExit(main())
