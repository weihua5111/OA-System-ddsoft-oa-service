package org.flowengine.system.integration;

import lombok.RequiredArgsConstructor;
import org.flowengine.system.service.EventBackboneActionPort;
import org.flowengine.workai.domain.port.WaEventBackbonePort;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * WorkAi 领域端口 → D1 Event Backbone 内核适配器。
 * 委托 {@link EventBackboneActionPort#publishRuntime}，使 AI 写操作事件进入
 * 事务 Outbox / Schema 门禁 / 重试与死信 / 幂等消费链路。
 */
@Component
@RequiredArgsConstructor
public class WorkAiEventBackboneAdapter implements WaEventBackbonePort {

    private final EventBackboneActionPort delegate;

    @Override
    public Map<String, Object> publish(String eventType, String version, String aggregateType, String aggregateId,
                                       Map<String, Object> payload, String correlationId) {
        return delegate.publishRuntime(eventType, version, aggregateType, aggregateId, payload, correlationId);
    }
}
