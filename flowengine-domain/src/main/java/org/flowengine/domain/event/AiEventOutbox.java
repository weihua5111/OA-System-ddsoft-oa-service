package org.flowengine.domain.event;

/**
 * AI-Native 事件 Outbox 端口。业务事务内写入，由中继器异步投递，保证至少一次。
 */
public interface AiEventOutbox {

    void append(OutboxMessage message);

    record OutboxMessage(String eventId, String eventType, String aggregateType, String aggregateId,
                         String tenantId, String partitionKey, String payloadJson) {
    }
}