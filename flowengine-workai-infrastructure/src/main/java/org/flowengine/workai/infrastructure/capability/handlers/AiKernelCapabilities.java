package org.flowengine.workai.infrastructure.capability.handlers;

import java.util.Map;
import java.util.UUID;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * AI 原生内核能力（2026-12-25）：把 14 个内核动作注册为运行时能力码，使契约可以进入
 * {@code spec/mapping/action-capability.json} 的 mappings（此前只能登记为规划态）。
 *
 * <p>统一约束：
 * <ul>
 *   <li>一律经 {@link OaActionGateway#invokeAction} 走 Action 网关：Manifest/权限/Policy/风险/HITL/幂等/审计
 *       全部由网关承担，本类不直写任何业务表（G3 写通道合规）。</li>
 *   <li>能力码与契约动作码同名，映射关系一一对应；参数 Schema 与
 *       {@code spec/schema/action/<action>.input.json} 保持一致。</li>
 *   <li>每次调用使用独立 requestKey（UUID），不与 AiCompat 兼容层、Agent OS 的幂等键冲突。</li>
 *   <li>网关拒绝（status=FAILED）时原样返回 code/message，不伪装成功。</li>
 * </ul>
 */
@Configuration
public class AiKernelCapabilities {

    private static final String AGENT_TASK_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"goal\":{\"type\":\"string\",\"description\":\"任务目标，必填\"},"
            + "\"taskType\":{\"type\":\"string\",\"description\":\"任务类型，缺省由内核决定\"},"
            + "\"intent\":{\"type\":\"string\",\"description\":\"意图标识\"},"
            + "\"maxSteps\":{\"type\":\"integer\",\"description\":\"最大步数\"},"
            + "\"inputs\":{\"type\":\"object\",\"description\":\"任务输入\"},"
            + "\"budgets\":{\"type\":\"object\",\"description\":\"预算约束\"}},"
            + "\"required\":[\"goal\"]}";

    private static final String ASSISTANT_CHAT_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"goal\":{\"type\":\"string\",\"description\":\"对话目标，必填\"},"
            + "\"taskType\":{\"type\":\"string\",\"description\":\"任务类型，缺省 assistant\"},"
            + "\"intent\":{\"type\":\"string\",\"description\":\"意图标识\"},"
            + "\"inputs\":{\"type\":\"object\",\"description\":\"对话上下文输入\"},"
            + "\"budgets\":{\"type\":\"object\",\"description\":\"预算约束\"}},"
            + "\"required\":[\"goal\"]}";

    private static final String AUTOMATION_RUN_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"goal\":{\"type\":\"string\",\"description\":\"运行目标，必填\"},"
            + "\"taskType\":{\"type\":\"string\",\"description\":\"任务类型，缺省 automation\"},"
            + "\"inputs\":{\"type\":\"object\",\"description\":\"自动化输入\"},"
            + "\"budgets\":{\"type\":\"object\",\"description\":\"预算约束\"}},"
            + "\"required\":[\"goal\"]}";

    private static final String EMPTY_SCHEMA = "{\"type\":\"object\",\"properties\":{}}";

    private static final String KNOWLEDGE_SEARCH_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"query\":{\"type\":\"string\",\"description\":\"检索词，必填\"},"
            + "\"limit\":{\"type\":\"integer\",\"description\":\"返回条数上限\"}},"
            + "\"required\":[\"query\"]}";

    private static final String MODEL_ROUTE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"capability\":{\"type\":\"string\",\"description\":\"能力标识，必填\"},"
            + "\"sensitiveData\":{\"type\":\"boolean\",\"description\":\"是否涉及敏感数据\"},"
            + "\"requiredRegion\":{\"type\":\"string\",\"description\":\"区域约束\"}},"
            + "\"required\":[\"capability\"]}";

    private static final String OPEN_API_CALL_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"consumer\":{\"type\":\"string\",\"description\":\"消费者标识，必填\"},"
            + "\"eventId\":{\"type\":\"string\",\"description\":\"事件 ID，必填（必须存在于本租户 Outbox）\"}},"
            + "\"required\":[\"consumer\",\"eventId\"]}";

    private static final String MEMORY_CONTEXT_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"subjectId\":{\"type\":\"string\",\"description\":\"主体标识，缺省为当前用户\"},"
            + "\"query\":{\"type\":\"string\",\"description\":\"检索词\"},"
            + "\"budgetTokens\":{\"type\":\"integer\",\"description\":\"Token 预算\"}}}";

    private static final String PROMPT_RESOLVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"code\":{\"type\":\"string\",\"description\":\"提示词编码，必填\"},"
            + "\"bucketKey\":{\"type\":\"string\",\"description\":\"灰度分桶键\"}},"
            + "\"required\":[\"code\"]}";

    private static final String SKILL_RESOLVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"code\":{\"type\":\"string\",\"description\":\"技能编码，必填\"},"
            + "\"bucketKey\":{\"type\":\"string\",\"description\":\"灰度分桶键\"}},"
            + "\"required\":[\"code\"]}";

    private static final String WORKFLOW_AI_STEP_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"goal\":{\"type\":\"string\",\"description\":\"步骤目标，必填\"},"
            + "\"taskType\":{\"type\":\"string\",\"description\":\"任务类型，缺省 workflow\"},"
            + "\"inputs\":{\"type\":\"object\",\"description\":\"步骤输入\"},"
            + "\"budgets\":{\"type\":\"object\",\"description\":\"预算约束\"}},"
            + "\"required\":[\"goal\"]}";

    private static final String EVAL_CASE_RUN_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"code\":{\"type\":\"string\",\"description\":\"套件编码，必填\"},"
            + "\"candidateVersion\":{\"type\":\"string\",\"description\":\"候选版本\"},"
            + "\"traceRef\":{\"type\":\"string\",\"description\":\"关联 trace\"}},"
            + "\"required\":[\"code\"]}";

    private static final String WORKAI_ENTRY_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"status\":{\"type\":\"string\",\"description\":\"按状态过滤，缺省不过滤\"}}}";

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways == null ? null : gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OaActionGateway 未装配，AI 内核能力不可用");
        }
        return gateway;
    }

    /** 统一委派：经 Action 网关真实执行（dryRun=false），独立幂等键。 */
    private static Map<String, Object> invoke(OaActionGateway gateway, CapabilityContext ctx,
                                              Map<String, Object> args, String actionCode) {
        String requestKey = "kernel:" + actionCode + ":" + UUID.randomUUID();
        return gateway.invokeAction(ctx.tenantId(), ctx.userId(), actionCode, null,
                args == null ? Map.of() : args, requestKey, true, null, Boolean.FALSE);
    }

    @Bean
    WaCapabilityHandler kernelAgentTaskCreate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("agent.task.create", "创建 Agent OS 任务",
                "以当前员工身份在 Agent OS 内核创建一条任务并交由确定性 Planner 执行（写操作，经 Action 网关审计）",
                "AI 内核", "WRITE", AGENT_TASK_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "agent.task.create"));
    }

    @Bean
    WaCapabilityHandler kernelAssistantChatDelegate(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("assistant.chat.delegate", "对话委派 Agent OS",
                "把一段对话目标委派给 Agent OS 内核规划执行（写操作，经 Action 网关审计）",
                "AI 内核", "WRITE", ASSISTANT_CHAT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "assistant.chat.delegate"));
    }

    @Bean
    WaCapabilityHandler kernelAutomationRun(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("automation.run", "运行自动化任务",
                "以当前员工身份触发一次自动化运行，由 Agent OS 内核按预算执行（写操作，经 Action 网关审计）",
                "AI 内核", "WRITE", AUTOMATION_RUN_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "automation.run"));
    }

    @Bean
    WaCapabilityHandler kernelCapabilityRoster(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("capability.roster", "数字员工能力名册",
                "查询本租户数字员工与其能力清单（只读）",
                "AI 内核", "READ", EMPTY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "capability.roster"));
    }

    @Bean
    WaCapabilityHandler kernelKnowledgeSearch(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("knowledge.search", "知识检索",
                "按检索词查询本租户知识文档（只读，受知识 ACL 约束）",
                "AI 内核", "READ", KNOWLEDGE_SEARCH_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "knowledge.search"));
    }

    @Bean
    WaCapabilityHandler kernelModelRoute(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("model.route", "模型路由选择",
                "按能力标识/敏感数据/区域约束选择可用模型端点（只读，不发起真实模型调用）",
                "AI 内核", "READ", MODEL_ROUTE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "model.route"));
    }

    @Bean
    WaCapabilityHandler kernelOpenApiCall(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("open.api.call", "事件幂等消费登记",
                "以指定消费者身份对一条已存在于本租户 Outbox 的事件做幂等消费登记（写操作；事件不存在一律拒绝）",
                "AI 内核", "WRITE", OPEN_API_CALL_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "open.api.call"));
    }

    @Bean
    WaCapabilityHandler kernelOpsDiagnose(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("ops.diagnose", "运行诊断快照",
                "获取本租户运行诊断快照（只读）",
                "AI 内核", "READ", EMPTY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "ops.diagnose"));
    }

    @Bean
    WaCapabilityHandler kernelPersonalMemoryContext(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("personal.memory.context", "个人记忆上下文",
                "按主体与检索词读取记忆上下文图（只读，默认当前用户）",
                "AI 内核", "READ", MEMORY_CONTEXT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "personal.memory.context"));
    }

    @Bean
    WaCapabilityHandler kernelPromptResolve(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("prompt.resolve", "解析已发布提示词",
                "按编码解析当前生效（ACTIVE/GRAY）的提示词版本（只读；无已发布版本时如实拒绝）",
                "AI 内核", "READ", PROMPT_RESOLVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "prompt.resolve"));
    }

    @Bean
    WaCapabilityHandler kernelSkillResolve(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("skill.resolve", "解析已发布技能",
                "按编码解析当前生效（ACTIVE/GRAY）的技能版本（只读；无已发布版本时如实拒绝）",
                "AI 内核", "READ", SKILL_RESOLVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "skill.resolve"));
    }

    @Bean
    WaCapabilityHandler kernelWorkflowAiStep(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("workflow.ai.step", "流程 AI 步骤",
                "把流程中的一个 AI 步骤委派给 Agent OS 内核执行（写操作，经 Action 网关审计）",
                "AI 内核", "WRITE", WORKFLOW_AI_STEP_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "workflow.ai.step"));
    }

    @Bean
    WaCapabilityHandler kernelEvalCaseRun(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("eval.case.run", "运行门禁套件",
                "真实运行一个已注册套件并落库运行结果（写操作；套件不存在一律拒绝）",
                "AI 内核", "WRITE", EVAL_CASE_RUN_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "eval.case.run"));
    }

    @Bean
    WaCapabilityHandler kernelWorkaiEntry(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("workai.entry", "统一内核入口",
                "查询本租户 Agent OS 任务列表，作为 AI 统一入口（只读）",
                "AI 内核", "READ", WORKAI_ENTRY_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, args, "workai.entry"));
    }
}
