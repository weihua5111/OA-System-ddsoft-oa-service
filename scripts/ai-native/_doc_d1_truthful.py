# -*- coding: utf-8 -*-
"""为 docs/ai-native 下与代码存在矛盾的验收记录追加“现状与偏差（如实）”章节。
只追加，不改写历史段落；幂等（已存在同名章节则跳过）。"""
import io
import os

BASE = r"D:\dev\ddsoft-oa-service\docs\ai-native"
MARK = "## 现状与偏差（如实，2026-12-25 复核）"

SECTIONS = {
    "d1-08-digital-employee.md": """
- 上文“评测结果（PASSED/0.95/20 用例）”与代码不符，已作废：`bootstrapRoster` 不执行任何真实评测套件，`evaluation` 一律 `status=NOT_EVALUATED / score=null / cases=0`；`traditionalParity=false`（未做真机/经典页对照回归）。
- 岗位权限串已改为 `spec/mapping/action-capability.json` 中已映射的真实能力码；本轮范围内无已映射能力码的 7 个岗位（合同审查官/工单派单员/HR 助手/资产盘点员/经营问数分析师/知识运营官/流程设计师）不再编造能力码，以 `DRAFT` 落库并在 manifest 标注 `capabilityStatus=no_mapped_capability_in_scope`；仅审批助手/会议纪要专员/任务协管员 3 个岗位有真实能力码，初始 `GRAY`。
- 未评测不得上线已由代码强制：`transition(activate)` 前置 `EvalOps.ciGate(AGENT, version, evalSuite)`，未通过抛 `[DE_EVAL_GATE_FAILED]`。
- 仍缺（需模型凭据或人工决策）：10 岗位真实 L2/L3 场景评测、意图完成率/人工接管率、KPI 达标数据、`spec/evals` 岗位套件。
- 证据现状：`evidence/D1-08-01`、`evidence/D1-08-02` 为 E-B 且带 `overclaim`，不得作为达标依据。
""",
    "d1-12-model-prompt.md": """
- 上文“运行时按 code 解析避免硬编码”与代码不符：`PromptSkillActionService.resolve` 目前没有运行时调用点，`AiChatEngine` 仍使用硬编码系统提示词（`WORKAI_SYSTEM_PROMPT`）。
- 评测门禁已改为真实口径：`submitEval(code,version,score)` 已废止并显式抛 `[PS_EVAL_REQUIRED]`；只接受真实评测运行 `evalRunId`，分数与结论从 `sys_eval_run` 回填（套件/目标类型/版本必须匹配）。HTTP `POST /prompt-skills/{code}/{version}/eval` 现支持 `evalRunId`，仍传 `score` 会被拒绝。
- `approve` 在 `evalStatus=PASSED` 之外，强制 `EvalOps.ciGate(kind, version, evalSuite)` 通过才可进灰度。
- Model Gateway 已接回既有 `AiLlmGateway`（`OpenAiCompatibleLlmGateway`），重试/限流/超时/协议复用既有实现；`mode=stub` 才会走回显桩且如实标注 `stub=true/measured=false`；token/成本/延迟改为真实计量，拿不到时返回 `measured=false` 与原因，不再使用合成公式。真实多模型调用仍需 `WORKAI_AI_*` 凭据。
- 证据现状：`evidence/D1-12-01`、`evidence/D1-12-02` 为 E-B 且带 `overclaim`。
""",
    "d1-14-evalops.md": """
- “Trace 回放复算”现已属实：`replayRun` 按 `suiteCode` 真实重跑并比对结果指纹，不可复现时返回 `reproducible=false` 与 `diff`；不再复制旧 run 冒充重跑。
- 评测执行不再自证通过：用例既无 `actual` 又不可执行时判失败（`MISSING_ACTUAL` / `NOT_EXECUTABLE` / `EXECUTION_ERROR` / `ASSERTION_FAILED`），失败样本保留 `dueAt=+24h` 并新增实时 `overdue`。
- CI 门禁已接入上线路径：`PromptSkill.approve` 与 `DigitalEmployee.transition(activate)` 均前置 `ciGate`。
- 自动回滚由新增 `ReleaseRollbackScheduler`（`@Scheduled`）按 `rollbackDueAt` 真实落 `ROLLED_BACK`；`reportMetrics` 的 `autoRollbackDeadlineWithin5Min` 改为按真实到期时间计算。
- `simulate` 改为逐条事件重放并统计真实 success/failed，不再硬编码 `failed=0`。
- 仍缺：失败样本 24h 整改闭环（无任务表，且不得改写历史 `failuresJson`）、真实模型 E-EVAL（无 `WORKAI_AI_*` 凭据）、`routeTraffic` 尚未接入 PromptSkill/模型路由/Agent 版本解析。
""",
    "d1-06-03-agent-mesh.md": """
- 协作场景已改为只使用已映射真实能力码：`approval`（`workflow.todo.list` / `workflow.inst.detail` / `workflow.task.approve`）、`task`（`collab.task.*`）、`meeting`（`meeting.*`）；原 `contract` / `ticket` 场景因本轮无已映射能力码已移除，传入会抛 `[MESH_SCENARIO_UNSUPPORTED]`。
- 权限不再接受 `*` 通配（与 D1-08-01 数字员工口径一致）：注册时拒绝 `[MESH_WILDCARD_FORBIDDEN]`，存量通配行在 `discover` 中以 `actionAllowed=false` 显式标注。
- 交接必须真正执行目标动作：`handoffInternal` 经 `ActionGatewayActionPort.invoke` 执行（`payload.execute=true` 才真实执行，否则 dry-run 校验）；网关拒绝一律 `WAITING_HUMAN` 并记录 `gateway_denied:<action>:<code>`，不再只记录边。
- 新增 `AgentMeshActionServiceTest`（6 项全绿）覆盖通配拒绝、场景校验、网关真实调用、网关拒绝升级、幂等去重与跳数防环。
- 仍缺：跨模块真实业务链路端到端回归（需真实业务数据与模型凭据）；`sys_mesh_agent` 与既有 Agent/数字员工注册表仍为两套表（架构合流未做）。
""",
    "d1-06-02-agent-budget.md": """
- 重试退避不再在事务内 `Thread.sleep`（会长时间占用数据库连接）：失败步骤记录 `backoffMs` + `finishedAt`，`executeTask` 在退避窗口未到时返回 `retryScheduled=true` 与 `nextAttemptAt`，由调用方再次驱动；步骤视图新增 `nextAttemptAt`。
- 步骤可通过 `inputs.actionBindings[stepKey|action] = {actionCode,args,execute}` 绑定真实能力码，绑定后经 `ActionGatewayActionPort` 真实执行；网关拒绝按失败处理（进入重试/死信），不得静默成功。
- 未绑定能力码的 `execute` 步骤不再谎报已执行：输出 `executed=false`、`executionMode=unbound-no-action`、`requiresActionBinding=true`。
- token/成本仍为按动作名的固定估算（无模型凭据无法真实计量），此事实保留。
- 新增 `AgentOsActionServiceTest`（8 项全绿）覆盖预算钳制、取消、退避不阻塞、重试耗尽落死信、绑定走网关、网关拒绝不判成功、未绑定不谎报。
- 证据现状：`evidence/D1-06-02` 为 E-B 且带 `overclaim`。
""",
    "d1-10-01-memory-fabric.md": """
- Context Graph 的对象/事件节点不再硬编码：改为读取本体注册中心 `OntologyRegistry.list(OBJECT|EVENT, ACTIVE)`；知识节点改为读取知识库已发布文档（不再恒为空）；返回 `nodesSource` 标明来源。
- `relevance` 改为按查询词真实命中率计算（无查询词时为 0 并标注 `relevanceBasis=no_query`）；`baselineTokens` 改为全部候选记忆不截断的真实 token 总量（`baselineBasis=all_candidates_untruncated`），不再使用 `4×budget` 合成值。
- 记忆合流已落地：新增迁移 `V20270201_01__memory_unify_fe_ai_memory.sql` 将 `fe_ai_memory` 历史数据幂等并入 `sys_memory_entry`；`JdbcAiContentRepository` 的个人记忆读写已切到 `sys_memory_entry`（`memory_key=legacy:*`、`source=fe_ai_memory:<category>:<source>`），`fe_ai_memory` 标记为废弃只读历史表，不再存在“两套并存”。
- 仍缺：语义检索（当前为 LIKE + 关键词，pgvector 与嵌入需模型凭据与 ADR-005 决策）；`sys_memory_entry` 与 `fe_ai_memory` 之外的第三套表已消除，但与 workai 侧记忆域模型仍需长期统一。
- 新增/更新 `MemoryFabricActionServiceTest`（4 项全绿）。
""",
    "d1-11-knowledge.md": """
- “ask 100% 引用覆盖”已作废：`citationCoverage` 改为实测（带引用的结果数 / 结果数），并返回 `citedCount` / `resultCount`；无结果时为 `0.0` 且 `grounded=false`，不再写死 `1.0`。
- 检索已消除 N+1：先按 ACL 过滤文档，再一次性批量取分块；无权文档不触发分块查询。
- 更新/回滚改为增量索引：按 `chunkNo + vectorHash` 复用未变更分块，只重算变更分块并删除多余分块，返回 `reindex={mode:incremental,reusedChunks,writtenChunks,deletedChunks}`，不再整篇删库重建。
- 仍缺（如实）：未复用既有 `AiDocParser` 做 PDF/DOCX/XLSX 解析（`upload` 仍只接收文本）；无 pgvector ANN 与 Rerank（需模型凭据与 ADR-005 决策）；`sys_knowledge_doc` 与既有 `fe_ai_knowledge_doc` 仍并存（架构合流未做）；恶意内容阻断率无评测语料。
- 新增 `KnowledgeActionServiceTest` 用例（7 项全绿）覆盖增量索引复用、越权 0 结果与引用覆盖率实测。
""",
}


def main():
    changed = []
    for name, body in SECTIONS.items():
        path = os.path.join(BASE, name)
        if not os.path.exists(path):
            print("MISS", name)
            continue
        with io.open(path, "r", encoding="utf-8") as f:
            text = f.read()
        if MARK in text:
            print("SKIP", name)
            continue
        if not text.endswith("\n"):
            text += "\n"
        text += "\n" + MARK + "\n" + body.strip() + "\n"
        with io.open(path, "w", encoding="utf-8", newline="\n") as f:
            f.write(text)
        changed.append(name)
    print("UPDATED", len(changed), changed)


if __name__ == "__main__":
    main()
