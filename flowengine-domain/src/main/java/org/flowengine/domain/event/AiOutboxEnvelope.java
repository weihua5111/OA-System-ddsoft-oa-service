package org.flowengine.domain.event;

import java.time.Instant;

/** Outbox 投递给下游的标准事件信封。 */
public record AiOutboxEnvelope(String eventId, String eventType, String aggregateType, String aggregateId,
                               String tenantId, String partitionKey, String payloadJson, Instant publishedAt) {
}