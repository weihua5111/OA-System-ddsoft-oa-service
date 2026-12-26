#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""生成 14 个「内核委派 action」的规范契约（幂等、可重复执行）。

背景：D1-12-03 的 AiCompat 兼容层会把旧 AI 页面委派到 14 个内核 action，
但 spec/actions 里没有这些契约，真实委派一律被 Action 网关以 ACTION_UNKNOWN 拒绝。
本脚本补齐：
  1. spec/ontology/<ObjectType>.json      —— 9 个内核对象（object_type 必须已注册，否则 spec-lint 报错）
  2. spec/actions/<action>.json           —— 14 条 Action 契约
  3. spec/schema/action/<action>.{input,output}.json —— 28 个 Schema 文件（运行时真的会加载）
  4. spec/mapping/action-capability.json  —— 写入 mappings（能力码与动作码同名）。
     运行时能力码由 workai-infrastructure 的 `AiKernelCapabilities` 真实注册
     （每个能力经 OaActionGateway.invokeAction 走 Action 网关，不直写业务表），
     并由 capability_inventory.py 扫源码落 spec/inventory/capabilities.json。
     若清单中查不到同名能力码，则退回 unimplemented_actions 并写明原因，不写悬空映射。

口径说明：
- permissions 与内核端口方法的真实权限守卫一致（requireRead=system:config:list、
  requireWrite=system:config:edit、OpsGovernance=monitor:online:list）。
- 只读动作 capability_type=QUERY / risk=L0；写动作 COMMAND / L1（不触发 L3/L4 的确认与审批硬约束）。
- events 一律为空数组：这些动作不发布领域事件，避免与 D1-04-01 Outbox 语义耦合。
- input_schema 显式声明 AiCompat 注入的 feature / legacyRoute / correlationId，且不设
  additionalProperties:false（网关的轻量校验器会在 false 时拒绝未声明参数）。
"""
from __future__ import annotations

import json
import pathlib

ROOT = pathlib.Path(__file__).resolve().parents[2]
SPEC = ROOT / "spec"
SCHEMA_DIR = SPEC / "schema" / "action"
ACTION_DIR = SPEC / "actions"
ONTOLOGY_DIR = SPEC / "ontology"
MAPPING = SPEC / "mapping" / "action-capability.json"

DRAFT = "https://json-schema.org/draft/2020-12/schema"

# ---------------------------------------------------------------- 对象类型
OBJECTS = [
    {
        "object_type": "AgentOsTask", "table": "sys_agent_os_task", "primary_key": "task_id",
        "display_name": "Agent OS 任务", "sensitive_level": "INTERNAL",
        "properties": [
            {"name": "taskId", "type": "Long", "required": True, "pii": False, "sensitive": False},
            {"name": "taskType", "type": "String", "required": False, "pii": False, "sensitive": False},
            {"name": "goal", "type": "String", "required": True, "pii": False, "sensitive": False},
            {"name": "status", "type": "String", "required": True, "pii": False, "sensitive": False},
        ],
        "states": ["ACTIVE"],
        "actions": ["agent.task.create", "assistant.chat.delegate", "automation.run",
                    "workflow.ai.step", "workai.entry"],
    },
    {
        "object_type": "DigitalEmployee", "table": "sys_digital_employee", "primary_key": "employee_id",
        "display_name": "数字员工", "sensitive_level": "INTERNAL",
        "properties": [
            {"name": "code", "type": "String", "required": True, "pii": False, "sensitive": False},
            {"name": "status", "type": "String", "required": True, "pii": False, "sensitive": False},
            {"name": "position", "type": "String", "required": False, "pii": False, "sensitive": False},
        ],
        "states": ["ACTIVE"],
        "actions": ["capability.roster"],
    },
    {
        "object_type": "KnowledgeDoc", "table": "sys_knowledge_doc", "primary_key": "doc_id",
        "display_name": "知识文档", "sensitive_level": "CONFIDENTIAL",
        "properties": [
            {"name": "docId", "type": "Long", "required": True, "pii": False, "sensitive": False},
            {"name": "title", "type": "String", "required": True, "pii": False, "sensitive": False},
            {"name": "status", "type": "String", "required": True, "pii": False, "sensitive": False},
        ],
        "states": ["ACTIVE"],
        "actions": ["knowledge.search"],
    },
    {
        "object_type": "ModelEndpoint", "table": "sys_model_endpoint", "primary_key": "endpoint_id",
        "display_name": "模型端点", "sensitive_level": "INTERNAL",
        "properties": [
            {"name": "endpointId", "type": "Long", "required": True, "pii": False, "sensitive": False},
            {"name": "capability", "type": "String", "required": True, "pii": False, "sensitive": False},
            {"name": "status", "type": "String", "required": True, "pii": False, "sensitive": False},
        ],
        "states": ["ACTIVE"],
        "actions": ["model.route"],
    },
    {
        "object_type": "EventConsumeLog", "table": "sys_event_consume_log", "primary_key": "consume_id",
        "display_name": "事件消费记录", "sensitive_level": "INTERNAL",
        "properties": [
            {"name": "consumer", "type": "String", "required": True, "pii": False, "sensitive": False},
            {"name": "eventId", "type": "String", "required": True, "pii": False, "sensitive": False},
        ],
        "states": ["ACTIVE"],
        "actions": ["open.api.call"],
    },
    {
        "object_type": "OpsDiagnosis", "table": None, "primary_key": "generatedAt",
        "display_name": "运行诊断快照", "sensitive_level": "INTERNAL",
        "properties": [
            {"name": "generatedAt", "type": "String", "required": True, "pii": False, "sensitive": False},
            {"name": "jvm", "type": "Object", "required": False, "pii": False, "sensitive": False},
        ],
        "states": ["ACTIVE"],
        "actions": ["ops.diagnose"],
    },
    {
        "object_type": "MemoryEntry", "table": "sys_memory_entry", "primary_key": "entry_id",
        "display_name": "记忆条目", "sensitive_level": "CONFIDENTIAL",
        "properties": [
            {"name": "entryId", "type": "Long", "required": True, "pii": False, "sensitive": False},
            {"name": "subjectId", "type": "String", "required": False, "pii": False, "sensitive": False},
            {"name": "content", "type": "String", "required": True, "pii": False, "sensitive": True},
        ],
        "states": ["ACTIVE"],
        "actions": ["personal.memory.context"],
    },
    {
        "object_type": "PromptSkill", "table": "sys_prompt_skill", "primary_key": "skill_id",
        "display_name": "提示词/技能版本", "sensitive_level": "INTERNAL",
        "properties": [
            {"name": "code", "type": "String", "required": True, "pii": False, "sensitive": False},
            {"name": "version", "type": "String", "required": True, "pii": False, "sensitive": False},
            {"name": "status", "type": "String", "required": True, "pii": False, "sensitive": False},
        ],
        "states": ["ACTIVE"],
        "actions": ["prompt.resolve", "skill.resolve"],
    },
    {
        "object_type": "EvalRun", "table": "sys_eval_run", "primary_key": "run_id",
        "display_name": "评测运行", "sensitive_level": "INTERNAL",
        "properties": [
            {"name": "runId", "type": "Long", "required": True, "pii": False, "sensitive": False},
            {"name": "suiteCode", "type": "String", "required": True, "pii": False, "sensitive": False},
            {"name": "status", "type": "String", "required": True, "pii": False, "sensitive": False},
        ],
        "states": ["ACTIVE"],
        "actions": ["eval.case.run"],
    },
]

# ---------------------------------------------------------------- Action 契约
# required_args: input_schema 的 required；props: 额外声明的业务入参（type/description）
ACTIONS = [
    {
        "action": "agent.task.create", "object_type": "AgentOsTask",
        "display_name": "创建 Agent OS 任务",
        "business_definition": "以调用者身份在 Agent OS 创建一条待执行任务（不隐式执行），用于承接旧 AI 页面委派",
        "capability_type": "COMMAND", "risk": "L1",
        "permissions": ["system:config:edit"],
        "preconditions": ["tenant context present", "subject authenticated", "permission: system:config:edit"],
        "effects": ["sys_agent_os_task 新增一条任务记录"],
        "required_args": ["goal"],
        "props": [
            ("goal", "string", "任务目标，必填"),
            ("taskType", "string", "任务类型，缺省由内核决定"),
            ("intent", "string", "意图标识"),
            ("maxSteps", "integer", "最大步数"),
            ("inputs", "object", "任务输入"),
            ("budgets", "object", "预算约束"),
        ],
    },
    {
        "action": "assistant.chat.delegate", "object_type": "AgentOsTask",
        "display_name": "对话委派为 Agent OS 任务",
        "business_definition": "把旧 AI 助手的一次对话请求委派为 Agent OS 任务（只建任务，不隐式执行）",
        "capability_type": "COMMAND", "risk": "L1",
        "permissions": ["system:config:edit"],
        "preconditions": ["tenant context present", "subject authenticated", "permission: system:config:edit"],
        "effects": ["sys_agent_os_task 新增一条任务记录"],
        "required_args": ["goal"],
        "props": [
            ("goal", "string", "对话目标，必填"),
            ("taskType", "string", "任务类型，缺省 assistant"),
            ("intent", "string", "意图标识"),
            ("inputs", "object", "对话上下文输入"),
            ("budgets", "object", "预算约束"),
        ],
    },
    {
        "action": "automation.run", "object_type": "AgentOsTask",
        "display_name": "自动化运行委派为 Agent OS 任务",
        "business_definition": "把旧自动化配置的一次运行委派为 Agent OS 任务（只建任务，执行由 Agent OS 显式步骤驱动）",
        "capability_type": "COMMAND", "risk": "L1",
        "permissions": ["system:config:edit"],
        "preconditions": ["tenant context present", "subject authenticated", "permission: system:config:edit"],
        "effects": ["sys_agent_os_task 新增一条任务记录"],
        "required_args": ["goal"],
        "props": [
            ("goal", "string", "运行目标，必填"),
            ("taskType", "string", "任务类型，缺省 automation"),
            ("inputs", "object", "自动化输入"),
            ("budgets", "object", "预算约束"),
        ],
    },
    {
        "action": "workflow.ai.step", "object_type": "AgentOsTask",
        "display_name": "工作流 AI 步骤委派",
        "business_definition": "把旧 AI 工作流的一个 AI 步骤委派为 Agent OS 任务（只建任务，不隐式执行）",
        "capability_type": "COMMAND", "risk": "L1",
        "permissions": ["system:config:edit"],
        "preconditions": ["tenant context present", "subject authenticated", "permission: system:config:edit"],
        "effects": ["sys_agent_os_task 新增一条任务记录"],
        "required_args": ["goal"],
        "props": [
            ("goal", "string", "步骤目标，必填"),
            ("taskType", "string", "任务类型，缺省 workflow"),
            ("inputs", "object", "步骤输入"),
            ("budgets", "object", "预算约束"),
        ],
    },
    {
        "action": "workai.entry", "object_type": "AgentOsTask",
        "display_name": "统一 AI 入口任务列表",
        "business_definition": "统一 AI 入口：读取当前租户下的 Agent OS 任务列表（只读）",
        "capability_type": "QUERY", "risk": "L0",
        "permissions": ["system:config:list"],
        "preconditions": ["tenant context present", "subject authenticated", "permission: system:config:list"],
        "effects": [],
        "required_args": [],
        "props": [("status", "string", "按状态过滤，缺省不过滤")],
    },
    {
        "action": "capability.roster", "object_type": "DigitalEmployee",
        "display_name": "数字员工能力清单",
        "business_definition": "读取当前租户的数字员工（岗位）清单（只读）",
        "capability_type": "QUERY", "risk": "L0",
        "permissions": ["system:config:list"],
        "preconditions": ["tenant context present", "subject authenticated", "permission: system:config:list"],
        "effects": [],
        "required_args": [],
        "props": [],
    },
    {
        "action": "knowledge.search", "object_type": "KnowledgeDoc",
        "display_name": "知识检索",
        "business_definition": "在当前租户知识库中检索（只读；命中结果与权限由 Knowledge 内核裁剪）",
        "capability_type": "QUERY", "risk": "L0",
        "permissions": ["system:config:list"],
        "preconditions": ["tenant context present", "subject authenticated", "permission: system:config:list"],
        "effects": [],
        "required_args": ["query"],
        "props": [("query", "string", "检索词，必填"), ("limit", "integer", "返回条数上限")],
    },
    {
        "action": "model.route", "object_type": "ModelEndpoint",
        "display_name": "模型路由选择",
        "business_definition": "按能力/敏感数据/区域约束选择可用模型端点（只读，不发起模型调用）",
        "capability_type": "QUERY", "risk": "L0",
        "permissions": ["system:config:list"],
        "preconditions": ["tenant context present", "subject authenticated", "permission: system:config:list"],
        "effects": [],
        "required_args": ["capability"],
        "props": [
            ("capability", "string", "能力标识，必填"),
            ("sensitiveData", "boolean", "是否涉及敏感数据"),
            ("requiredRegion", "string", "区域约束"),
        ],
    },
    {
        "action": "open.api.call", "object_type": "EventConsumeLog",
        "display_name": "开放接口事件幂等消费",
        "business_definition": "以指定消费者身份对一条已存在于本租户 Outbox 的事件做幂等消费登记（写消费记录，重复消费返回 duplicate；事件不存在一律拒绝）",
        "capability_type": "COMMAND", "risk": "L1",
        "permissions": ["system:config:edit"],
        "preconditions": ["tenant context present", "subject authenticated", "permission: system:config:edit",
                          "eventId 必须存在于本租户 sys_event_outbox，否则以 EVENT_NOT_FOUND 拒绝"],
        "effects": ["sys_event_consume_log 新增一条消费记录"],
        "required_args": ["consumer", "eventId"],
        "props": [("consumer", "string", "消费者标识，必填"), ("eventId", "string", "事件 ID，必填")],
    },
    {
        "action": "ops.diagnose", "object_type": "OpsDiagnosis",
        "display_name": "运行诊断",
        "business_definition": "读取当前节点运行诊断快照（只读）",
        "capability_type": "QUERY", "risk": "L0",
        "permissions": ["monitor:online:list"],
        "preconditions": ["tenant context present", "subject authenticated", "permission: monitor:online:list"],
        "effects": [],
        "required_args": [],
        "props": [],
    },
    {
        "action": "personal.memory.context", "object_type": "MemoryEntry",
        "display_name": "个人记忆上下文图",
        "business_definition": "读取指定主体的记忆上下文图（只读；预算与裁剪由 Memory Fabric 决定）",
        "capability_type": "QUERY", "risk": "L0",
        "permissions": ["system:config:list"],
        "preconditions": ["tenant context present", "subject authenticated", "permission: system:config:list"],
        "effects": [],
        "required_args": [],
        "props": [
            ("subjectId", "string", "主体标识，缺省为当前用户"),
            ("query", "string", "检索词"),
            ("budgetTokens", "integer", "Token 预算"),
        ],
    },
    {
        "action": "prompt.resolve", "object_type": "PromptSkill",
        "display_name": "解析生效提示词",
        "business_definition": "解析指定提示词编码当前生效的版本（只读）",
        "capability_type": "QUERY", "risk": "L0",
        "permissions": ["system:config:list"],
        "preconditions": ["tenant context present", "subject authenticated", "permission: system:config:list"],
        "effects": [],
        "required_args": ["code"],
        "props": [("code", "string", "提示词编码，必填"), ("bucketKey", "string", "灰度分桶键")],
    },
    {
        "action": "skill.resolve", "object_type": "PromptSkill",
        "display_name": "解析生效技能",
        "business_definition": "解析指定技能编码当前生效的版本（只读）",
        "capability_type": "QUERY", "risk": "L0",
        "permissions": ["system:config:list"],
        "preconditions": ["tenant context present", "subject authenticated", "permission: system:config:list"],
        "effects": [],
        "required_args": ["code"],
        "props": [("code", "string", "技能编码，必填"), ("bucketKey", "string", "灰度分桶键")],
    },
    {
        "action": "eval.case.run", "object_type": "EvalRun",
        "display_name": "运行评测套件",
        "business_definition": "以调用者身份运行一次评测套件并落评测运行记录（真实写；无模型凭据时内核会如实失败）",
        "capability_type": "COMMAND", "risk": "L1",
        "permissions": ["system:config:edit"],
        "preconditions": ["tenant context present", "subject authenticated", "permission: system:config:edit"],
        "effects": ["sys_eval_run 新增一条评测运行记录"],
        "required_args": ["code"],
        "props": [
            ("code", "string", "评测套件编码，必填"),
            ("candidateVersion", "string", "候选版本"),
            ("traceRef", "string", "关联 trace"),
        ],
    },
]

COMPAT_PROPS = [
    ("feature", "string", "AiCompat 兼容层注入的旧功能标识"),
    ("legacyRoute", "string", "AiCompat 兼容层注入的旧路由"),
    ("correlationId", "string", "AiCompat 兼容层注入的关联 ID（同时作为幂等键）"),
]


def write_json(path: pathlib.Path, data) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def build_ontology(obj: dict) -> dict:
    out = {
        "object_type": obj["object_type"],
        "version": "1.0.0",
        "display_name": obj["display_name"],
        "module": "flowengine-system",
        "primary_key": obj["primary_key"],
        "tenant_scoped": True,
        "sensitive_level": obj["sensitive_level"],
        "properties": obj["properties"],
        "states": obj["states"],
        "transitions": [],
        "actions": obj["actions"],
        "events": [],
        "owner": "ai-platform-team",
    }
    if obj.get("table"):
        out["table"] = obj["table"]
    return out


def build_manifest(a: dict) -> dict:
    return {
        "action": a["action"],
        "version": "1.0.0",
        "object_type": a["object_type"],
        "display_name": a["display_name"],
        "business_definition": a["business_definition"],
        "capability_type": a["capability_type"],
        "risk": a["risk"],
        "requires_confirmation": False,
        "requires_human_approval": False,
        "preconditions": a["preconditions"],
        "effects": a["effects"],
        "dry_run": True,
        "audience": ["ai_compat"],
        "permissions": a["permissions"],
        "data_scope": "tenant",
        "input_schema": "spec/schema/action/%s.input.json" % a["action"],
        "output_schema": "spec/schema/action/%s.output.json" % a["action"],
        "idempotency": {"strategy": "request_key", "ttl_seconds": 86400},
        "slo": {"p95_ms": 800, "p99_ms": 2000, "availability": "99.9%"},
        "events": [],
        "audit": {"required": True, "include_diff": False, "pii_fields": []},
        "agent_allowed": True,
    }


def build_input_schema(a: dict) -> dict:
    props = {}
    for name, typ, desc in a["props"]:
        props[name] = {"type": typ, "description": desc}
    for name, typ, desc in COMPAT_PROPS:
        props[name] = {"type": typ, "description": desc}
    schema = {
        "$schema": DRAFT,
        "title": "%s input" % a["action"],
        "type": "object",
        "properties": props,
    }
    if a["required_args"]:
        schema["required"] = list(a["required_args"])
    return schema


def build_output_schema(a: dict) -> dict:
    return {
        "$schema": DRAFT,
        "title": "%s output" % a["action"],
        "type": "object",
        "properties": {
            "status": {"type": "string", "description": "内核返回状态"},
            "result": {"type": "object", "description": "内核返回体（结构由内核决定）"},
        },
        "additionalProperties": True,
    }


def update_mapping(actions: list[str]) -> tuple[int, int]:
    """把 14 个内核动作写进 mappings（能力码与动作码同名）。

    运行时能力码由 `AiKernelCapabilities`（workai-infrastructure）真实注册，
    并由 capability_inventory.py 扫源码落 spec/inventory/capabilities.json。
    若某个能力码在清单里查不到（例如能力类被删/改名），该动作**不**进 mappings，
    而是退回 unimplemented_actions 并写明原因——绝不写一条指向不存在能力码的映射（G4 会判红）。
    """
    data = json.loads(MAPPING.read_text(encoding="utf-8"))
    inv_path = SPEC / "inventory" / "capabilities.json"
    runtime_codes: set[str] = set()
    if inv_path.exists():
        inv = json.loads(inv_path.read_text(encoding="utf-8"))
        runtime_codes = {str(c.get("code")) for c in inv.get("capabilities", [])}

    mappings = data.setdefault("mappings", [])
    mapped = {str(m.get("action")) for m in mappings if isinstance(m, dict)}
    planned = data.setdefault("unimplemented_actions", [])
    planned_by_action = {str(x.get("action")): x for x in planned if isinstance(x, dict)}

    mapped_added = 0
    kept_planned = 0
    for code in actions:
        if code in runtime_codes:
            if code not in mapped:
                mappings.append({"action": code, "capability_code": code})
                mapped_added += 1
            # 已映射的动作不得同时留在规划态
            if code in planned_by_action:
                planned.remove(planned_by_action[code])
                del planned_by_action[code]
        else:
            kept_planned += 1
            if code not in planned_by_action:
                planned.append({
                    "action": code,
                    "status": "planned",
                    "reason": ("内核委派动作：契约已登记并由 Action 网关 + 执行器真实分派，"
                               "但运行时能力清单 spec/inventory/capabilities.json 中查不到同名能力码，"
                               "不能进入 mappings，暂登记为规划态以满足 G4 双向对账。"),
                })

    mappings.sort(key=lambda m: str(m.get("action")))
    data["mappings"] = mappings
    data["unimplemented_actions"] = planned
    MAPPING.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return mapped_added, kept_planned


def main() -> int:
    for obj in OBJECTS:
        write_json(ONTOLOGY_DIR / ("%s.json" % obj["object_type"]), build_ontology(obj))
    for a in ACTIONS:
        write_json(ACTION_DIR / ("%s.json" % a["action"]), build_manifest(a))
        write_json(SCHEMA_DIR / ("%s.input.json" % a["action"]), build_input_schema(a))
        write_json(SCHEMA_DIR / ("%s.output.json" % a["action"]), build_output_schema(a))
    added, kept = update_mapping([a["action"] for a in ACTIONS])
    print("[kernel-contracts] objects=%d actions=%d schemas=%d mapping_added=%d kept_planned=%d" % (
        len(OBJECTS), len(ACTIONS), len(ACTIONS) * 2, added, kept))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
