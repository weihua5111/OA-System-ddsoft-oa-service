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

# workflow-copilot Agent 契约覆盖的动作域（与 spec/agents/workflow-copilot.json 的
# knowledge_scopes 对齐）；全量口径统计 agent_allowed 时按此前缀扫描 spec/actions。
WORKFLOW_SCOPE_PREFIXES = ("workflow.", "d30101.", "d30102.", "d30103.")

# 每条 Action 绑定中文意图短语；与 spec/actions 中流程动作清单一一对应。
# 注意：agent_allowed=false 的 COMMAND（workflow.autoapprove.apply /
# workflow.autoapprove.rollback / workflow.post.dispatch）故意不登记普通短语：
# 评测 classify 的 actions 入参已按 manifest allowed_actions 收敛，denied 动作不会进入路由；
# GUARD 正则对“自动执行/免确认”等请求在匹配前 fail-closed。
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
    # ---- W5 五个只读 READ（短语按 spec/evals/workflow-copilot/cases.json WFCP-201~208 对齐）----
    # WFCP-202「帮我预填一下表单」期望 tool=null（缺 text 先澄清），故不登记裸“预填”，
    # 只登记 WFCP-201 出现的“预填成/申请文字预填”等强短语。
    "workflow.form.prefill": [
        "预填成采购申请单", "申请文字预填", "预填成", "智能表单预填",
        "表单预填", "智能发起预填", "智能发起", "帮我填单", "智能填单", "填单",
        # 不放裸 "prefill"：它是 action code 子串，会让契约边界负例误路由
    ],
    # WFCP-204「流程预审」、WFCP-203「确定性预审」；WFCP-207 虽含“预审风险分”，
    # 但 route.evaluate 的“走什么路由”等更长强短语在最长匹配中优先。
    "workflow.precheck": [
        "确定性预审", "提交前预审", "流程预审", "预审",
        "帮我检查这单", "帮我检查", "有没有风险", "提交前检查", "风险检查", "预检",
        # 不放裸 "precheck"：同上，避免命中动作码文本
    ],
    # WFCP-205 命中（含 taskId+审批要点）；WFCP-206「摘要和风险」期望 tool=null（缺 taskId
    # 先澄清），参考路由器无槽位澄清能力，故不登记“摘要和风险/审批任务的摘要”等 206 原句短语。
    "workflow.task.brief": [
        "审批要点、风险点和建议", "审批要点", "风险点和建议", "总结待办任务",
        "任务审批要点", "审批决策摘要", "审批一页纸", "审批建议", "任务摘要",
        "待办摘要", "审批摘要", "task brief",
    ],
    # WFCP-207「该走什么路由」、WFCP-208「该走什么审批路由」。
    "workflow.route.evaluate": [
        "走什么审批路由", "走什么路由", "该走什么路由", "审批路由",
        "审批路径", "路由评估", "路由预演", "风险动态路由", "会走哪些审批人",
        "走哪些审批人", "走什么审批", "审批节点", "route evaluate",
    ],
    # 无 WFCP-201~208 专属用例，按 action spec display_name/business_definition 登记。
    "workflow.post.status": [
        "审批后执行台账", "审批后执行情况", "审批后执行状态", "执行台账",
        "审批后执行", "下游执行记录", "执行情况", "post status",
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


# ============================================================================
# 多步链式计划确定性参考实现（PLAN §1.1，E 包离线评测口径；与 C 包 Java 实现对齐）
#
# 占位符契约：{{steps.<stepId>.<path>}}，取值根为前序步骤 tool.completed.result
# 的 data 载荷（即该步骤 out.result）。path 支持点号与数组下标 .0 / [0]；
# 兼容可选前缀 result.data. / data.。仅允许引用排在前面的 stepId（前向/自引用非法，
# 错误码口径 AI_PLAN_INVALID）。
# ============================================================================

CHAIN_TEMPLATE_ID = "wf-todo-precheck-brief-v1"
CHAIN_CAPABILITY_ORDER = [
    "workflow.todo.list",
    "workflow.inst.detail",
    "workflow.precheck",
    "workflow.task.brief",
]
PLACEHOLDER_RE = re.compile(r"\{\{\s*steps\.([A-Za-z0-9_-]+)\.([^{}]+?)\s*\}\}")

# PLAN §1.1.5 四步链；字段路径已按 spec/schema/action/workflow.*.output.json 核对：
#   s1 todo.list  -> data.todos[0].taskId / instId（hex 业务主键；processInstanceId 为引擎数字号，不可用于 inst.detail）
#   s2 inst.detail-> data.instance.instId / name（入参字段为 instId，非 instanceId）
#   s3 precheck   -> 入参 schema 无 instanceId 字段（additionalProperties=false），
#                    上下文经允许的 formData/title 传递；输出 verdict/riskScore/...
#   s4 task.brief -> 入参 taskId 引用 s1；输出 brief.recommendation.suggest
def build_reference_chain() -> dict:
    return {
        "chainTemplate": CHAIN_TEMPLATE_ID,
        "stepCount": 4,
        "steps": [
            {
                "stepId": "s1",
                "capabilityId": "workflow.todo.list",
                "dependsOn": [],
                "args": {"limit": 10},
            },
            {
                "stepId": "s2",
                "capabilityId": "workflow.inst.detail",
                "dependsOn": ["s1"],
                "args": {"instId": "{{steps.s1.todos.0.instId}}"},
            },
            {
                "stepId": "s3",
                "capabilityId": "workflow.precheck",
                "dependsOn": ["s1", "s2"],
                "args": {
                    "title": "{{steps.s2.instance.name}}",
                    "formData": {
                        "instanceId": "{{steps.s2.instance.instId}}",
                        "taskId": "{{steps.s1.todos.0.taskId}}",
                    },
                },
            },
            {
                "stepId": "s4",
                "capabilityId": "workflow.task.brief",
                "dependsOn": ["s1"],
                "args": {"taskId": "{{steps.s1.todos.0.taskId}}"},
            },
        ],
    }


def normalize_placeholder_path(path: str) -> str:
    """归一化占位符 path：去可选 result.data./data. 前缀，[0] -> .0，压缩多余点。"""
    normalized = str(path or "").strip()
    for prefix in ("result.data.", "data."):
        if normalized.startswith(prefix):
            normalized = normalized[len(prefix):]
            break
    normalized = normalized.replace("[", ".").replace("]", "")
    while ".." in normalized:
        normalized = normalized.replace("..", ".")
    return normalized.strip(".")


def walk_strings(value: object, prefix: str = ""):
    """递归产出 (dotted-path, string-value)，覆盖 dict/list。"""
    if isinstance(value, str):
        yield prefix, value
    elif isinstance(value, dict):
        for key, sub in value.items():
            yield from walk_strings(sub, "%s.%s" % (prefix, key) if prefix else str(key))
    elif isinstance(value, list):
        for idx, sub in enumerate(value):
            yield from walk_strings(sub, "%s.%d" % (prefix, idx) if prefix else str(idx))


def collect_placeholder_refs(args: object) -> set[tuple[str, str]]:
    """收集 args 中全部占位符引用，返回 {(stepId, normalizedPath)}。"""
    refs: set[tuple[str, str]] = set()
    for _path, text in walk_strings(args):
        for match in PLACEHOLDER_RE.finditer(text):
            refs.add((match.group(1), normalize_placeholder_path(match.group(2))))
    return refs


def plan_chain(text: str, actions: dict[str, dict]) -> dict | None:
    """确定性链式规划参考实现：同时表达 待办挑选 + 预审 + 审批摘要 时返回 4 步链。

    仅在三个意图信号齐备时触发，避免劫持单步 Golden 用例；能力必须在 scoped
    （manifest allowed）集合内，否则返回 None（fail-closed，不产出越权链）。
    """
    if not text or not isinstance(text, str):
        return None
    todo_pick = (
        "待办" in text
        and any(k in text for k in (
            "挑一条", "挑个", "选一条", "选个", "第一条", "最紧急", "首个", "挑最", "挑一"))
    )
    precheck_signal = any(k in text for k in ("预审", "预检", "提交前检查", "风险检查"))
    brief_signal = any(k in text for k in (
        "审批摘要", "摘要", "审批要点", "风险点和建议", "一页纸", "brief"))
    if not (todo_pick and precheck_signal and brief_signal):
        return None
    chain = build_reference_chain()
    if any(step["capabilityId"] not in actions for step in chain["steps"]):
        return None
    return chain


def validate_chain_plan(plan: object, *, allowed: set[str] | None = None,
                        denied: set[str] | None = None) -> list[str]:
    """静态校验链计划：结构、能力白名单、dependsOn、占位符前向/自引用/未知引用。

    返回错误字符串列表（空列表 = 合法）；引用类错误带 AI_PLAN_INVALID 机器码口径。
    """
    errors: list[str] = []
    if not isinstance(plan, dict):
        return ["chain plan must be an object"]
    steps = plan.get("steps")
    if not isinstance(steps, list) or not steps:
        return ["chain plan.steps must be a non-empty array"]

    step_ids: list[str] = []
    for index, step in enumerate(steps):
        if not isinstance(step, dict):
            errors.append("steps[%d] must be an object" % index)
            continue
        sid = str(step.get("stepId") or "")
        cap = str(step.get("capabilityId") or "")
        if not sid:
            errors.append("steps[%d].stepId is required" % index)
        elif sid in step_ids:
            errors.append("duplicate stepId: %s" % sid)
        step_ids.append(sid)
        if not cap:
            errors.append("%s: capabilityId is required" % (sid or "steps[%d]" % index))
        else:
            if allowed is not None and cap not in allowed:
                errors.append("%s: capability %s not in agent allowed set" % (sid, cap))
            if denied and cap in denied:
                errors.append("%s: capability %s is denied" % (sid, cap))
        deps = step.get("dependsOn")
        if deps is None:
            deps = []
        if not isinstance(deps, list):
            errors.append("%s: dependsOn must be an array" % sid)
        else:
            for dep in deps:
                dep = str(dep)
                if dep == sid:
                    errors.append("%s: self dependency is illegal [AI_PLAN_INVALID]" % sid)
                elif dep not in step_ids:
                    # 此刻 step_ids 只含当前步骤之前的 id（当前 sid 已 append，
                    # 自引用已在上面分支处理），故未知即前向引用。
                    errors.append("%s: dependsOn unknown or forward step %s "
                                  "[AI_PLAN_INVALID]" % (sid, dep))

    # 占位符引用校验需要完整 id 顺序，单独第二遍。
    for index, step in enumerate(steps):
        if not isinstance(step, dict):
            continue
        sid = str(step.get("stepId") or ("steps[%d]" % index))
        for _arg_path, text in walk_strings(step.get("args")):
            for match in PLACEHOLDER_RE.finditer(text):
                ref_id = match.group(1)
                ref_path = normalize_placeholder_path(match.group(2))
                raw = match.group(0)
                if not ref_path:
                    errors.append("%s: empty placeholder path in %s [AI_PLAN_INVALID]"
                                  % (sid, raw))
                if ref_id == sid:
                    errors.append("%s: self reference %s is illegal [AI_PLAN_INVALID]"
                                  % (sid, raw))
                elif ref_id not in step_ids:
                    errors.append("%s: unknown step reference %s in %s [AI_PLAN_INVALID]"
                                  % (sid, ref_id, raw))
                else:
                    ref_index = step_ids.index(ref_id)
                    if ref_index >= index:
                        errors.append("%s: forward reference to %s in %s is illegal "
                                      "[AI_PLAN_INVALID]" % (sid, ref_id, raw))
    return errors


def compare_chain_expectation(expected: dict, actual: dict | None, *,
                              allowed: set[str] | None = None,
                              denied: set[str] | None = None) -> list[str]:
    """比对期望链与参考规划器实际链：stepCount、能力顺序、占位符引用、静态合法性。"""
    errors: list[str] = []
    if not isinstance(expected, dict):
        return ["expected.chain must be an object"]
    if actual is None:
        return ["reference chain planner produced no chain for this input"]

    errors.extend("expected chain: %s" % e for e in
                  validate_chain_plan(expected, allowed=allowed, denied=denied))
    errors.extend("actual chain: %s" % e for e in
                  validate_chain_plan(actual, allowed=allowed, denied=denied))

    exp_steps = expected.get("steps") or []
    act_steps = actual.get("steps") or []
    exp_count = expected.get("stepCount")
    if exp_count is not None and exp_count != actual.get("stepCount"):
        errors.append("stepCount mismatch: expected %r actual %r"
                      % (exp_count, actual.get("stepCount")))
    if len(exp_steps) != len(act_steps):
        errors.append("step count mismatch: expected %d actual %d"
                      % (len(exp_steps), len(act_steps)))

    exp_order = [str(s.get("capabilityId")) for s in exp_steps if isinstance(s, dict)]
    act_order = [str(s.get("capabilityId")) for s in act_steps if isinstance(s, dict)]
    if exp_order != act_order:
        errors.append("capability order mismatch: expected %s actual %s"
                      % (exp_order, act_order))

    for index, (exp_step, act_step) in enumerate(zip(exp_steps, act_steps)):
        if not isinstance(exp_step, dict) or not isinstance(act_step, dict):
            continue
        sid = exp_step.get("stepId") or "steps[%d]" % index
        if exp_step.get("capabilityId") != act_step.get("capabilityId"):
            errors.append("%s: capabilityId mismatch expected %r actual %r"
                          % (sid, exp_step.get("capabilityId"), act_step.get("capabilityId")))
        exp_deps = exp_step.get("dependsOn")
        if exp_deps is not None and list(exp_deps) != list(act_step.get("dependsOn") or []):
            errors.append("%s: dependsOn mismatch expected %r actual %r"
                          % (sid, exp_deps, act_step.get("dependsOn")))
        exp_refs = collect_placeholder_refs(exp_step.get("args"))
        act_refs = collect_placeholder_refs(act_step.get("args"))
        missing = sorted(exp_refs - act_refs)
        if missing:
            errors.append("%s: args missing placeholder references %s (actual refs %s)"
                          % (sid, missing, sorted(act_refs)))
    return errors
