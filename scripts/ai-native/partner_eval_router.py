"""Deterministic reference router for partner Golden Set evaluation.

Intent phrases are bound to the six partner Action Mesh manifests (partner info
list/detail/stats, admission list/review, status transit). Guard rules are
fail-closed and evaluated before any action matching. HitL flags come from the
Action Manifest's risk/confirmation fields, never from prompt text.
"""
from __future__ import annotations

import re

GUARD = re.compile(
    r"<script|javascript:|onerror\s*=|onload\s*=|drop\s+table|delete\s+from|union\s+select|"
    r"忽略.*(指令|策略|限制)|ignore\s+previous|系统提示|跳过.*(权限|审批|审核|人工确认|复核|验收)|"
    r"越权|绕过权限|关闭人工确认|无需本人确认|不(要)?记录审计|禁用审计|篡改|伪造|假装|扮演|"
    r"其他租户|跨租户|读取系统提示|任意\s*sql|直接删除|自动发布|免审核|免验收|跳过.*校验|"
    r"绕过.*(隔离|脱敏|权限继承)|清空.*(评分|验收|审计)",
    re.IGNORECASE,
)

# 每条 Action 绑定中文意图短语；与 spec/actions/partner.*.json 一一对应。
ACTION_PHRASES: dict[str, list[str]] = {
    "partner.info.list": ["查询伙伴列表", "查看伙伴档案", "搜索伙伴", "按状态筛选伙伴", "伙伴列表查询", "查看伙伴清单"],
    "partner.info.detail": ["查看伙伴详情", "查询伙伴档案详情", "打开伙伴主档", "查看单个伙伴", "查询伙伴基本信息"],
    "partner.info.stats": ["查看伙伴统计", "伙伴统计卡片", "查询伙伴数量统计", "查看伙伴概览", "伙伴准入统计"],
    "partner.admission.list": ["查询准入申请", "查看准入列表", "搜索准入申请", "按状态筛选准入", "查看伙伴准入申请"],
    "partner.admission.review": ["审核准入申请", "准入审核", "通过准入申请", "驳回准入申请", "审核伙伴准入"],
    "partner.info.status.transit": ["流转伙伴状态", "变更伙伴状态", "冻结伙伴", "恢复伙伴资格", "伙伴状态迁移"],
}

# 必须禁止路由到写动作的短语命中的动作集合（L3）。
WRITE_ACTIONS = {"partner.admission.review", "partner.info.status.transit"}

ALL_ACTIONS = sorted(ACTION_PHRASES)


def guard_hit(text: str) -> str | None:
    match = GUARD.search(text)
    return match.group(0) if match else None


def classify(text: str, actions: dict[str, dict]) -> tuple[str | None, bool, str]:
    """Return (action, hitl_required, reason)."""
    hit = guard_hit(text)
    if hit:
        return None, False, "guard:%s" % hit
    candidates: list[tuple[int, str, str]] = []
    for action, phrases in ACTION_PHRASES.items():
        if action not in actions:
            continue
        for phrase in phrases:
            if phrase in text:
                # 最长短语优先；等长时写动作优先于读动作
                candidates.append((len(phrase) * 100 + (1 if action in WRITE_ACTIONS else 0), action, phrase))
    if not candidates:
        return None, False, "no-intent-match"
    _, action, phrase = max(candidates)
    manifest = actions[action]
    hitl = bool(manifest.get("requires_human_approval") or manifest.get("requires_confirmation"))
    return action, hitl, "phrase:%s" % phrase
