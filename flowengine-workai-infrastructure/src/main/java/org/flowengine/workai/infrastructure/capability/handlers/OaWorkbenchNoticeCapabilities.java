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
 * 工作台布局（workbench.layout.*）与公告发布（notice.publish）AI 能力。
 *
 * <p>能力码与 Action 契约码一一同名；全部经 {@link OaActionGateway#invokeAction} 走 Action 网关闸门
 * （权限/Policy/Schema/风险/HITL/幂等/审计/事件 Outbox），本类不直接访问业务表。
 */
@Configuration
public class OaWorkbenchNoticeCapabilities {

    private static final String LAYOUT_SCHEMA = "{\"type\":\"object\",\"properties\":{"
            + "\"viewMode\":{\"type\":\"string\",\"enum\":[\"CLASSIC\",\"AI\"],\"description\":\"视图模式：CLASSIC 传统卡片 / AI 视图\"},"
            + "\"cards\":{\"type\":\"array\",\"items\":{\"type\":\"object\"},\"description\":\"卡片配置数组\"},"
            + "\"requestKey\":{\"type\":\"string\",\"description\":\"幂等键，可空\"}},"
            + "\"additionalProperties\":true}";

    private static final String NOTICE_PUBLISH_SCHEMA = "{\"type\":\"object\",\"required\":[\"noticeTitle\"],"
            + "\"properties\":{"
            + "\"noticeTitle\":{\"type\":\"string\",\"maxLength\":50,\"description\":\"公告标题，必填，不超过50字\"},"
            + "\"noticeType\":{\"type\":\"string\",\"enum\":[\"1\",\"2\"],\"description\":\"公告类型：1通知 2公告，默认2\"},"
            + "\"noticeContent\":{\"type\":\"string\",\"description\":\"公告内容\"},"
            + "\"status\":{\"type\":\"string\",\"enum\":[\"0\",\"1\"],\"description\":\"公告状态：0正常 1关闭，默认0\"},"
            + "\"remark\":{\"type\":\"string\",\"description\":\"备注\"}},"
            + "\"additionalProperties\":true}";

    private static OaActionGateway requireGateway(ObjectProvider<OaActionGateway> gateways) {
        OaActionGateway gateway = gateways == null ? null : gateways.getIfAvailable();
        if (gateway == null) {
            throw new IllegalStateException("OaActionGateway 未装配，工作台/公告能力不可用");
        }
        return gateway;
    }

    private static Map<String, Object> invoke(OaActionGateway gateway, CapabilityContext ctx,
                                              String actionCode, Map<String, Object> args) {
        String requestKey = "kernel:" + actionCode + ":" + UUID.randomUUID();
        return gateway.invokeAction(ctx.tenantId(), ctx.userId(), actionCode, null,
                args == null ? Map.of() : args, requestKey, true, null, Boolean.FALSE);
    }

    @Bean
    WaCapabilityHandler workbenchLayoutCards(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("workbench.layout.cards", "工作台卡片数据源",
                "查询当前员工权限内的统一卡片数据源（只读，经 Action 网关审计）",
                "工作台", "READ", LAYOUT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, "workbench.layout.cards", args));
    }

    @Bean
    WaCapabilityHandler workbenchLayoutSave(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("workbench.layout.save", "保存工作台布局",
                "保存传统卡片或 AI 视图布局（写操作，经 Action 网关权限/幂等/审计）",
                "工作台", "WRITE", LAYOUT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, "workbench.layout.save", args));
    }

    @Bean
    WaCapabilityHandler workbenchLayoutPin(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("workbench.layout.pin", "固定 AI 视图为传统卡片",
                "将 AI 生成视图固定为传统卡片（写操作，经 Action 网关权限/幂等/审计）",
                "工作台", "WRITE", LAYOUT_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, "workbench.layout.pin", args));
    }

    @Bean
    WaCapabilityHandler noticePublish(ObjectProvider<OaActionGateway> gateways) {
        return new SimpleCapability("notice.publish", "发布公告",
                "以当前登录员工身份发布系统公告（L2 写操作，经 Action 网关人工确认/HITL 后发布并落 NoticePublished 事件）",
                "公告", "WRITE", NOTICE_PUBLISH_SCHEMA,
                (ctx, args) -> invoke(requireGateway(gateways), ctx, "notice.publish", args));
    }
}
