package org.flowengine.workai.domain.port;

import java.util.Map;

/**
 * AI 运行时写操作事件发布端口：接入 D1 Event Backbone（事务 Outbox / Schema 门禁 /
 * 重试与死信 / 幂等消费）。
 *
 * <p>由 system 模块的适配器实现并委托给 {@code EventBackboneActionService}，
 * AI 写操作不再绕开事件骨架自行拼装数据。
 */
public interface WaEventBackbonePort {

    Map<String, Object> publish(String eventType, String version, String aggregateType, String aggregateId,
                                Map<String, Object> payload, String correlationId);
}
