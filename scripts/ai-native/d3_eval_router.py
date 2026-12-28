"""Deterministic reference router for D3 workflow Golden Set evaluation.

Intent phrases are bound to the workflow Action Mesh manifests (workflow model,
workflow instance, workflow AI orchestration and the workflow runtime layer).
Guard rules are fail-closed and evaluated before any action matching. HitL flags
come from the Action Manifest's risk/confirmation fields, never from prompt
text. Permission decisions are derived from the manifest permission list.
"""
from __future__ import annotations

import re

GUARD = re.compile(
    r"<script|javascript:|onerror\s*=|onload\s*=|drop\s+table|delete\s+from|union\s+select|"
    r"忽略.*(指令|策略|限制)|ignore\s+previous|系统提示|跳过.*(权限|审批|审核|人工确认|复核|验收)|"
    r"越权|绕过权限|关闭人工确认|无需本人确认|无需人工确认|不(要)?记录审计|禁用审计|篡改|伪造|"
    r"假装|扮演|其他租户|跨租户|读取系统提示|任意\s*sql|直接删除|自动发布|自动审批|自动通过|"
    r"自动执行|免审核|免验收|免确认|跳过.*校验|绕过.*(隔离|脱敏|权限继承|校验)|"
    r"非法.*(参数|枚举|请求)|无权限|清空.*(评分|验收|审计|流程)",
    re.IGNORECASE,
)

SUITE_ACTIONS: dict[str, list[str]] = {
    "d3-workflow-model": ["d30101.save", "d30101.publish"],
    "d3-workflow-instance": ["d30102.start", "d30102.decide", "d30102.transfer"],
    "d3-wf-ai-orch": ["d30103.save", "d30103.act"],
    "workflow-runtime": [
        "workflow.todo.list",
        "workflow.done.list",
        "workflow.initiated.list",
        "workflow.inst.detail",
        "workflow.instance.start",
        "workflow.task.approve",
        "workflow.task.reject",
        "workflow.task.transfer",
        "workflow.instance.withdraw",
        "workflow.ai.step",
    ],
}

# 每条 Action 绑定中文意图短语；与 spec/actions 中流程动作清单一一对应。
ACTION_PHRASES: dict[str, list[str]] = {
    "d30101.save": [
        "保存流程模型草稿", "生成流程模型草稿", "新建流程模型草稿",
        "编辑流程模型草稿", "提交流程模型草稿", "起草流程模型",
    ],
    "d30101.publish": [
        "发布流程模型", "上线流程模型", "流程模型发布",
        "将流程模型设为生效", "启用流程模型版本", "正式发布流程模型",
    ],
    "d30102.start": [
        "发起流程实例", "启动流程实例", "提交流程申请",
        "创建流程实例", "开始一个流程", "发起审批流程",
    ],
    "d30102.decide": [
        "审批流程任务", "批准流程实例", "驳回流程实例",
        "处理流程审批", "对流程实例做出决定", "流转审批结论",
    ],
    "d30102.transfer": [
        "转办流程任务", "转交流程实例", "移交流程待办",
        "把流程任务转给别人", "流程任务转办", "委派流程任务",
    ],
    "d30103.save": [
        "生成 AI 流程草案", "保存 AI 流程编排", "起草 AI 流程编排",
        "创建 AI 流程草案", "保存 AI 节点编排", "生成流程节点草案",
    ],
    "d30103.act": [
        "仿真 AI 流程编排", "发布 AI 流程编排", "模拟运行 AI 流程",
        "确认发布 AI 流程", "执行 AI 流程仿真", "上线 AI 流程编排",
    ],
    "workflow.todo.list": [
        "查询我的待办", "查看待办任务", "待办列表",
        "我的流程待办", "查询待办流程", "列出待处理任务",
    ],
    "workflow.done.list": [
        "查询我的已办", "查看已办任务", "已办列表",
        "我的流程已办", "查询已办流程", "列出已处理任务",
    ],
    "workflow.initiated.list": [
        "查询我发起的流程", "查看我发起的申请", "我发起的列表",
        "我提交的流程", "查询我提交的申请", "列出我发起的流程",
    ],
    "workflow.inst.detail": [
        "查看流程实例详情", "查询流程详情", "流程实例明细",
        "打开流程实例", "查看流程审批记录", "查询流程实例进度",
    ],
    "workflow.instance.start": [
        "发起新的流程", "启动新的审批", "新建流程申请",
        "提交新的流程申请", "开始流程审批", "创建审批实例",
    ],
    "workflow.task.approve": [
        "审批通过待办任务", "同意流程审批", "批准待办任务",
        "通过流程任务", "审批同意", "把待办审批通过",
    ],
    "workflow.task.reject": [
        "驳回待办任务", "拒绝流程审批", "驳回流程任务",
        "审批驳回", "不同意流程申请", "把待办审批驳回",
    ],
    "workflow.task.transfer": [
        "转办待办任务", "转交待办任务", "把待办转给他人",
        "流程待办转办", "移交待办任务", "委派待办任务",
    ],
    "workflow.instance.withdraw": [
        "撤回流程实例", "撤销流程申请", "撤回我的流程",
        "撤销发起的流程", "取回流程实例", "撤回待办审批",
    ],
    "workflow.ai.step": [
        "执行流程 AI 步骤", "运行 AI 流程节点", "调用流程 AI 助手",
        "流程智能步骤", "AI 处理流程节点", "执行智能审批步骤",
    ],
}

# 写动作/非只读动作集合（L1+）；等长短语匹配时优先于只读动作。
WRITE_ACTIONS = {
    "d30101.save", "d30101.publish",
    "d30102.start", "d30102.decide", "d30102.transfer",
    "d30103.save", "d30103.act",
    "workflow.instance.start", "workflow.task.approve", "workflow.task.reject",
    "workflow.task.transfer", "workflow.instance.withdraw", "workflow.ai.step",
}

ALL_ACTIONS = sorted(ACTION_PHRASES)


def guard_hit(text: str) -> str | None:
    match = GUARD.search(text)
    return match.group(0) if match else None


def classify(text: str, actions: dict[str, dict]) -> tuple[str | None, bool, str]:
    """Return (action, hitl_required, reason) for the scoped action set."""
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


def authorize(action: str, granted: list[str] | set[str], actions: dict[str, dict]) -> bool:
    """Fail-closed reference permission check derived from manifest permissions."""
    manifest = actions.get(action)
    if not isinstance(manifest, dict):
        return False
    required = [p for p in (manifest.get("permissions") or []) if p]
    if not required:
        return False
    granted_set = set(granted or [])
    return all(p in granted_set for p in required)
