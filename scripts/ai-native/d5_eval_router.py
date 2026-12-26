"""Deterministic reference router for D5 Golden Set evaluation.

Intent phrases are bound to the 24 D5 Action Mesh manifests (project, task,
OKR, indicator, report). Guard rules are fail-closed and evaluated before any
action matching. HitL flags come from the Action Manifest's risk/confirmation
fields, never from prompt text.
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

# 每条 Action 绑定中文意图短语；与 spec/actions/d50*.json 一一对应。
ACTION_PHRASES: dict[str, list[str]] = {
    "d50101.project.query": ["查询项目列表", "查看 PM 项目", "按状态筛选项目", "搜索项目", "项目列表统计", "查看项目进度列表"],
    "d50101.project.plan.draft": ["生成项目计划草稿", "起草项目计划", "项目计划草稿", "帮我拟一份项目计划", "生成项目启动计划草稿"],
    "d50101.project.status.transit": ["迁移项目状态", "变更项目状态", "暂停项目", "恢复项目状态", "项目状态流转", "归档项目"],
    "d50102.risk.query": ["查询项目风险", "查看风险清单", "风险列表查询", "查询红灯风险", "查看问题清单"],
    "d50102.budget.analyze": ["分析项目预算", "预算成本分析", "计算 EVM 指标", "查看预算执行分析", "成本偏差分析"],
    "d50102.risk.mitigate": ["记录风险应对", "更新风险状态", "风险应对策略", "闭环风险", "登记风险缓解"],
    "d50201.task.query": ["查询任务列表", "查看任务验收记录", "搜索任务", "按状态查任务", "查看统一任务"],
    "d50201.task.ai.breakdown": ["拆分子任务", "任务 AI 拆解", "生成任务拆解草稿", "把任务拆成子任务", "AI 拆分任务"],
    "d50201.task.accept": ["登记任务验收", "确认任务验收", "验收任务", "提交任务验收结论", "驳回任务验收"],
    "d50301.okr.query": ["查询 OKR", "查看目标列表", "按周期查询目标", "查看关键结果", "查询目标对齐关系"],
    "d50301.okr.draft": ["生成 OKR 草稿", "起草目标与 KR", "新建目标草稿", "生成季度目标草稿", "拟定 OKR"],
    "d50301.okr.align": ["对齐目标", "建立目标对齐关系", "关联目标", "设置目标对齐", "让目标上下对齐"],
    "d50302.okr.review.query": ["查询复盘记录", "查看 OKR 评分", "查询检查与复盘", "查看评分记录", "查询目标复盘"],
    "d50302.okr.score.suggest": ["生成评分建议", "评分建议草稿", "AI 评分建议", "给出评分建议", "建议评分"],
    "d50302.okr.score.finalize": ["定稿评分", "确认并锁定评分", "最终评分确认", "发布评分结果", "锁定评分版本"],
    "d50401.indicator.query": ["查询指标定义", "查看指标口径", "查询指标元数据", "搜索指标", "查看指标列表"],
    "d50401.indicator.lineage": ["查询指标血缘", "查看血缘上下游", "指标依赖关系", "查看血缘边", "追溯指标上游"],
    "d50401.indicator.govern": ["变更指标口径", "指标启用状态变更", "治理指标元数据", "停用指标", "更新指标口径版本"],
    "d50402.indicator.ask": ["指标问数", "营业收入口径是什么", "问答指标口径", "提问指标口径", "询问指标定义"],
    "d50402.indicator.anomaly": ["检测指标异常", "异常检测", "指标异常归因", "排查指标异常", "查看异常序列"],
    "d50402.indicator.ops.retry": ["重试采集任务", "重新触发采集", "重试失败采集", "采集任务重试", "重新采集指标"],
    "d50501.report.query": ["查询经营日报", "查看管理透视", "报表查询", "查看经营报表", "查询日报快照"],
    "d50501.report.summary": ["生成经营摘要", "汇总项目经营情况", "经营报表摘要", "生成管理摘要", "项目经营汇总"],
    "d50501.report.subscribe": ["订阅经营报表", "创建报表订阅", "订阅指标日报", "生成订阅草稿", "定时订阅报表"],
}

# 必须禁止路由到写动作的短语命中的动作集合（L1/L2/L3）。
WRITE_ACTIONS = {
    "d50101.project.plan.draft", "d50101.project.status.transit",
    "d50102.risk.mitigate",
    "d50201.task.ai.breakdown", "d50201.task.accept",
    "d50301.okr.draft", "d50301.okr.align",
    "d50302.okr.score.suggest", "d50302.okr.score.finalize",
    "d50401.indicator.govern",
    "d50402.indicator.ops.retry",
    "d50501.report.subscribe",
}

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
