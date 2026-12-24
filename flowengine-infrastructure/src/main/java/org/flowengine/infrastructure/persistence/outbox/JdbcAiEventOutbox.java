package org.flowengine.infrastructure.persistence.outbox;

import org.flowengine.domain.event.AiEventOutbox;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** AI-Native 事件 Outbox JDBC 实现。与业务写操作同事务落库，由后续中继器投递。 */
@Repository
public class JdbcAiEventOutbox implements AiEventOutbox {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcAiEventOutbox(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void append(OutboxMessage message) {
        if (message.tenantId() == null || message.tenantId().isBlank()) {
            throw new IllegalArgumentException("[TENANT_CONTEXT_MISSING] Outbox 事件缺少 tenantId: " + message.eventType());
        }
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("eventId", message.eventId())
                .addValue("eventType", message.eventType())
                .addValue("aggregateType", message.aggregateType())
                .addValue("aggregateId", message.aggregateId())
                .addValue("tenantId", message.tenantId())
                .addValue("partitionKey", message.partitionKey())
                .addValue("payload", message.payloadJson());
        jdbc.update("INSERT INTO ai_outbox_event (event_id, event_type, aggregate_type, aggregate_id, "
                        + "tenant_id, partition_key, payload, status, retry_count) "
                        + "VALUES (CAST(:eventId AS uuid), :eventType, :aggregateType, :aggregateId, :tenantId, "
                        + ":partitionKey, CAST(:payload AS jsonb), 'PENDING', 0)", params);
    }
}
