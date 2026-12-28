package org.flowengine.studio.application.action;

import java.util.Map;

/**
 * Studio 传统 REST 写入口的统一 Action 网关端口。
 * <p>
 * 20261227-chenweihua：REST 兼容入口经此端口委派到 {@code ActionGatewayActionPort.invoke}，
 * 与 AI 原生 /action/invoke 共用同一 Action 契约、Policy、幂等、HITL、Event Backbone Outbox
 * 与调用审计链；入口层只做参数解析与结果投影，业务规则仍留在领域服务，绝不绕过网关直连领域服务。
 */
public interface StudioWriteActionPort {

    /**
     * 委派一个 studio.* 写 Action，返回 Action Gateway 原始回执
     * （status/invocationId/result/eventsPublished，或 PENDING_CONFIRMATION/hitlId/confirmCode）。
     *
     * @param actionCode  Action 编码（如 studio.page.patch）
     * @param args        已按 input_schema 解析好的参数
     * @param requestKey  幂等键；为空时由适配器生成 studio-rest:&lt;userId&gt;:&lt;uuid&gt;（20261227-chenweihua）
     * @param confirmCode HITL 确认码；未确认的写 Action 不带确认码会返回 PENDING_CONFIRMATION
     */
    Map<String, Object> invoke(String actionCode, Map<String, Object> args, String requestKey, String confirmCode);
}
