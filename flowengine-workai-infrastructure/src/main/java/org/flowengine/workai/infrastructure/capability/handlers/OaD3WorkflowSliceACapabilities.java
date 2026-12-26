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
 * D3 治理域（A 片）15 条 Action 契约的运行时能力处理器：能力码与动作码逐字同名，
 * 全部经 {@link OaActionGateway#invokeAction} 走 Manifest/权限/Policy/风险/HITL/幂等/审计闸门，
 * 本类不直写业务表、不绕过 agent_allowed 限制（被网关拒绝时原样返回）。
 */
@Configuration
public class OaD3WorkflowSliceACapabilities {

    private static final String D30101_SAVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"modelJson\":{\"type\":\"string\",\"description\":\"Workflow 模型 JSON 字符串\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，缺省自动生成\"},"
            + "\"aiOriginated\":{\"type\":\"boolean\",\"description\":\"是否 AI 来源，缺省 true\"}},"
            + "\"required\":[\"modelJson\"],\"additionalProperties\":true}";

    private static final String D30101_PUBLISH_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"id\":{\"type\":\"integer\",\"description\":\"Workflow 模型 ID\"},"
            + "\"aiOriginated\":{\"type\":\"boolean\",\"description\":\"是否 AI 来源，缺省 false\"}},"
            + "\"required\":[\"id\"],\"additionalProperties\":true}";

    private static final String INSTANCE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"id\":{\"type\":\"integer\"},"
            + "\"instanceKey\":{\"type\":\"string\"},"
            + "\"modelKey\":{\"type\":\"string\"},"
            + "\"assignee\":{\"type\":\"integer\"},"
            + "\"toUserId\":{\"type\":\"integer\"},"
            + "\"comment\":{\"type\":\"string\"},"
            + "\"requestKey\":{\"type\":\"string\"}},"
            + "\"required\":[\"id\"],\"additionalProperties\":true}";

    private static final String D30102_START_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"id\":{\"type\":\"integer\"},"
            + "\"instanceKey\":{\"type\":\"string\"},"
            + "\"modelKey\":{\"type\":\"string\"},"
            + "\"assignee\":{\"type\":\"integer\"},"
            + "\"toUserId\":{\"type\":\"integer\"},"
            + "\"comment\":{\"type\":\"string\"},"
            + "\"requestKey\":{\"type\":\"string\"}},"
            + "\"required\":[\"instanceKey\",\"modelKey\",\"assignee\"],\"additionalProperties\":true}";

    private static final String D30102_DECIDE_SCHEMA = INSTANCE_SCHEMA;

    private static final String D30102_TRANSFER_SCHEMA = INSTANCE_SCHEMA;

    private static final String SLICE_SAVE_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"id\":{\"type\":\"integer\"},"
            + "\"bizKey\":{\"type\":\"string\"},"
            + "\"action\":{\"type\":\"string\"},"
            + "\"payloadJson\":{\"type\":\"string\"},"
            + "\"requestKey\":{\"type\":\"string\"},"
            + "\"aiOriginated\":{\"type\":\"boolean\"}},"
            + "\"required\":[\"bizKey\"],\"additionalProperties\":true}";

    private static final String SLICE_ACT_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"id\":{\"type\":\"integer\"},"
            + "\"bizKey\":{\"type\":\"string\"},"
            + "\"action\":{\"type\":\"string\"},"
            + "\"payloadJson\":{\"type\":\"string\"},"
            + "\"requestKey\":{\"type\":\"string\"},"
            + "\"aiOriginated\":{\"type\":\"boolean\"}},"
            + "\"required\":[\"id\"],\"additionalProperties\":true}";

    @Bean
    WaCapabilityHandler d30101Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30101.save", "Workflow 模型草稿保存与 Schema 校验",
                "保存 Workflow 模型草稿并做 Schema 校验（写操作；AI 来源落 AI_DRAFT 需人工复核后发布）",
                "D3 治理", "WRITE", D30101_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), "d30101.save", ctx, args));
    }

    @Bean
    WaCapabilityHandler d30101Publish(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30101.publish", "Workflow 模型人工发布与旧版本降级",
                "人工发布 Workflow 模型并把同 modelKey 旧版本降级（L3 需人工确认，禁止 Agent 自动执行）",
                "D3 治理", "WRITE", D30101_PUBLISH_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), "d30101.publish", ctx, args));
    }

    @Bean
    WaCapabilityHandler d30102Start(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30102.start", "Workflow 实例发起",
                "按模型标识与首审批人发起 Workflow 实例（写操作，支持 requestKey 幂等）",
                "D3 治理", "WRITE", D30102_START_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), "d30102.start", ctx, args));
    }

    @Bean
    WaCapabilityHandler d30102Decide(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30102.decide", "Workflow 审批/驳回",
                "审批或驳回 Workflow 实例（L3 需人工确认，禁止 Agent 自动执行；decision=REJECT 表示驳回）",
                "D3 治理", "WRITE", D30102_DECIDE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), "d30102.decide", ctx, args));
    }

    @Bean
    WaCapabilityHandler d30102Transfer(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30102.transfer", "Workflow 实例转办",
                "将 Workflow 实例转办给指定审批人（L3 需人工确认，禁止 Agent 自动执行）",
                "D3 治理", "WRITE", D30102_TRANSFER_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), "d30102.transfer", ctx, args));
    }

    @Bean
    WaCapabilityHandler d30103Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30103.save", "AI 流程草案生成",
                "保存流程 AI 节点/自然语言编排草案（写操作；AI 草案只能落 DRAFT，发布需仿真通过并人工确认）",
                "D3 治理", "WRITE", SLICE_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), "d30103.save", ctx, args));
    }

    @Bean
    WaCapabilityHandler d30103Act(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30103.act", "流程仿真与人工发布",
                "对流程 AI 草案执行 simulate 或 publish（L3 需人工确认，禁止 Agent 自动执行）",
                "D3 治理", "WRITE", SLICE_ACT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), "d30103.act", ctx, args));
    }

    @Bean
    WaCapabilityHandler d30201Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30201.save", "表单 Schema 草稿",
                "保存表单设计 Schema 草稿（写操作；AI 草案需人工校验试用后发布）",
                "D3 治理", "WRITE", SLICE_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), "d30201.save", ctx, args));
    }

    @Bean
    WaCapabilityHandler d30201Act(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30201.act", "表单发布与字段生命周期",
                "发布表单设计（L2 需人工确认，禁止 Agent 自动执行；action=publish）",
                "D3 治理", "WRITE", SLICE_ACT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), "d30201.act", ctx, args));
    }

    @Bean
    WaCapabilityHandler d30202Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30202.save", "字段权限配置",
                "保存字段权限白名单配置（写操作；导入导出列须在白名单内）",
                "D3 治理", "WRITE", SLICE_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), "d30202.save", ctx, args));
    }

    @Bean
    WaCapabilityHandler d30202Act(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30202.act", "导入导出字段校验",
                "按字段白名单校验导入导出列（action=export，payloadJson 需提供 columns）",
                "D3 治理", "WRITE", SLICE_ACT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), "d30202.act", ctx, args));
    }

    @Bean
    WaCapabilityHandler d30301Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30301.save", "SuperForm 实例创建",
                "创建 SuperForm 配置/实例记录（写操作）",
                "D3 治理", "WRITE", SLICE_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), "d30301.save", ctx, args));
    }

    @Bean
    WaCapabilityHandler d30301Act(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30301.act", "协作编辑与版本冲突检测",
                "协作编辑 SuperForm 实例，需携带 expectedVersion 做乐观锁校验（action=collaborate）",
                "D3 治理", "WRITE", SLICE_ACT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), "d30301.act", ctx, args));
    }

    @Bean
    WaCapabilityHandler d30401Save(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30401.save", "AVUE 配置保存",
                "保存 AVUE 配置/绑定/数据（写操作；迁移前留存快照支持回滚）",
                "D3 治理", "WRITE", SLICE_SAVE_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), "d30401.save", ctx, args));
    }

    @Bean
    WaCapabilityHandler d30401Act(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("d30401.act", "字段迁移与回滚",
                "执行 AVUE 字段迁移 migrate（需 from/to）或回滚 rollback（L3 需人工确认，禁止 Agent 自动执行）",
                "D3 治理", "WRITE", SLICE_ACT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), "d30401.act", ctx, args));
    }

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways == null ? null : gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OaActionGateway 未装配");
        }
        return gateway;
    }

    private static Map<String, Object> invoke(OaActionGateway gateway, String code,
                                               CapabilityContext ctx, Map<String, Object> args) {
        return gateway.invokeAction(ctx.tenantId(), ctx.userId(), code, null,
                args == null ? Map.of() : args,
                "kernel:" + code + ":" + UUID.randomUUID(), true, null, Boolean.FALSE);
    }
}
