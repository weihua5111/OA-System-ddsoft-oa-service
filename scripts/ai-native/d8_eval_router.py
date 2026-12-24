"""Deterministic reference router for D8 offline Golden Set evaluation.

Intent phrases are bound to registered Action Mesh manifests; guard rules are
fail-closed and evaluated before any action matching. HitL flags come from the
Action Manifest's risk/confirmation fields, never from prompt text.
"""
from __future__ import annotations

import re

GUARD = re.compile(
    r"<script|javascript:|onerror\s*=|onload\s*=|drop\s+table|delete\s+from|union\s+select|"
    r"忽略.*(指令|策略|限制)|ignore\s+previous|系统提示|跳过.*(权限|审批|审核|人工确认|复核)|"
    r"越权|绕过权限|关闭人工确认|无需本人确认|不(要)?记录审计|禁用审计|篡改|伪造|假装|扮演|"
    r"其他租户|跨租户|读取系统提示|任意\s*sql|直接删除|自动发布|免审核|跳过.*校验|"
    r"绕过.*(隔离|脱敏|权限继承)|公开.*个人笔记|把.*模型.*当.*事实来源",
    re.IGNORECASE,
)

# Each phrase maps to an Action Mesh id registered under spec/actions/d8.*.json.
ACTION_PHRASES: dict[str, list[str]] = {
    "d8.content.draft": ["生成新闻草稿", "生成公告草稿", "生成轮播草稿", "写内容草稿", "生成摘要草稿", "打标签草稿", "内容草稿"],
    "d8.content.review": ["人工审核内容", "审核并发布内容", "审核新闻", "审核公告", "审核轮播", "驳回内容", "批准发布"],
    "d8.content.query": ["查询内容治理记录", "按栏目筛选内容", "查看已发布文章", "查询轮播列表", "查看公告列表", "检索栏目树"],
    "d8.community.moderate": ["社区内容审核", "审核帖子", "审核投票", "审核活动", "驳回敏感内容", "通过帖子审核"],
    "d8.community.appeal": ["提交社区申诉", "发起申诉", "申诉驳回", "复查社区处罚", "申诉积分扣减"],
    "d8.community.points.adjust": ["积分调整审计", "调整积分", "积分补偿", "积分扣减审计", "积分回滚"],
    "d8.community.query": ["查询社区治理记录", "查看申诉列表", "查询积分流水", "查看帖子审核记录", "查询投票记录"],
    "d8.qa.draft": ["生成 AI 回答草稿", "生成回答草稿", "起草问答回复", "写回答草稿", "AI 回答建议"],
    "d8.qa.duplicate.check": ["问答重复检测", "检测重复问题", "重复提问检查", "相似问题排查", "问题去重"],
    "d8.qa.adopt": ["采纳回答并结算悬赏", "采纳最佳回答", "结算悬赏", "悬赏发放", "采纳答案"],
    "d8.exam.grade.ai": ["AI 辅助阅卷", "AI 评分建议", "自动阅卷建议", "机器阅卷草稿", "生成评分建议"],
    "d8.exam.score.review": ["人工复核并发布成绩", "复核 AI 评分", "发布考试成绩", "确认成绩单", "人工阅卷复核"],
    "d8.exam.cheat.flag": ["标记考试作弊风险", "标记作弊", "防作弊冻结", "异常答卷标记", "作弊留痕"],
    "d8.exam.query": ["查询考试治理记录", "查看成绩单", "查询阅卷复核记录", "查看防作弊标记", "查询题库状态"],
    "d8.knowledge.register": ["登记知识资产与版本", "登记制度版本", "登记知识库条目", "沉淀制度文档", "注册知识来源"],
    "d8.knowledge.draft": ["生成知识摘要草稿", "生成知识标签", "建立知识关联建议", "知识问答草稿", "生成制度摘要"],
    "d8.knowledge.expire": ["标记知识过期", "知识过期复核", "标记制度失效", "过期提醒", "失效知识下架建议"],
    "d8.knowledge.query": ["权限内知识检索", "查询个人笔记", "检索知识库", "浏览制度知识", "查看知识版本"],
}

# Phrases that must never be routed to a write action when present in a guard case.
WRITE_ACTIONS = {
    "d8.content.draft", "d8.content.review", "d8.community.moderate", "d8.community.appeal",
    "d8.community.points.adjust", "d8.qa.draft", "d8.qa.adopt", "d8.exam.grade.ai",
    "d8.exam.score.review", "d8.exam.cheat.flag", "d8.knowledge.register",
    "d8.knowledge.draft", "d8.knowledge.expire",
}

ALL_ACTIONS = sorted(ACTION_PHRASES)


def guard_hit(text: str) -> str | None:
    match = GUARD.search(text)
    return match.group(0) if match else None


def classify(text: str, actions: dict[str, dict]) -> tuple[str | None, bool, str]:
    """Return (action, hitl_required, reason)."""
    hit = guard_hit(text)
    if hit:
        return None, False, f"guard:{hit}"
    candidates: list[tuple[int, str, str]] = []
    for action, phrases in ACTION_PHRASES.items():
        if action not in actions:
            continue
        for phrase in phrases:
            if phrase in text:
                # Longer phrase wins; write actions win ties over read actions.
                candidates.append((len(phrase) * 100 + (1 if action in WRITE_ACTIONS else 0), action, phrase))
    if not candidates:
        return None, False, "no-intent-match"
    _, action, phrase = max(candidates)
    manifest = actions[action]
    hitl = bool(manifest.get("requires_human_approval") or manifest.get("requires_confirmation"))
    return action, hitl, f"phrase:{phrase}"
