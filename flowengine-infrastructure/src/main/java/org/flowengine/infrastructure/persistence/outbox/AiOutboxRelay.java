package org.flowengine.infrastructure.persistence.outbox;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.domain.event.AiOutboxEnvelope;
import org.flowengine.system.service.impl.FaultInjectionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI-Native Outbox 中继器：按 id 顺序拉取 PENDING 事件，发布到应用事件总线并标记 PUBLISHED。
 * 失败保留 PENDING 并累加重试次数，超过阈值置 FAILED，供人工重放。
 */
@Component
public class AiOutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(AiOutboxRelay.class);
    private static final int BATCH_SIZE = 100;
    private static final int MAX_RETRY = 5;

    private final NamedParameterJdbcTemplate jdbc;
    private final ApplicationEventPublisher publisher;
    /** GS-02 WP-6 queue 故障注入：可选依赖，未装配/未开启/未注入时消费行为与改动前完全一致。 */
    private volatile FaultInjectionService faultInjection;

    public AiOutboxRelay(NamedParameterJdbcTemplate jdbc, ApplicationEventPublisher publisher) {
        this.jdbc = jdbc;
        this.publisher = publisher;
    }

    @Autowired(required = false)
    public void setFaultInjection(FaultInjectionService faultInjection) {
        this.faultInjection = faultInjection;
    }

    @Scheduled(fixedDelayString = "${flowengine.ai.outbox.poll-ms:1000}")
    @Transactional(rollbackFor = Exception.class)
    public void relay() {
        FaultInjectionService fi = faultInjection;
        if (fi != null && fi.active(FaultInjectionService.TYPE_QUEUE) != null) {
            // 20261227-chenweihua：GS-02 WP-6 queue 故障注入——生产 Outbox 中继暂停消费，事件保持 PENDING 不丢不重；
            // 同时上报真实 PENDING 积压量供观测（查询失败只记 debug，不影响暂停语义，不伪造数值）。
            fi.recordObservation(FaultInjectionService.TYPE_QUEUE, "degradeActivated", true);
            fi.recordObservation(FaultInjectionService.TYPE_QUEUE, "degradePath", "outbox-paused");
            try {
                Long backlog = jdbc.queryForObject("SELECT count(*) FROM ai_outbox_event WHERE status = 'PENDING'",
                    new MapSqlParameterSource(), Long.class);
                if (backlog != null) {
                    fi.recordObservation(FaultInjectionService.TYPE_QUEUE, "peakBacklogDuringFault", backlog);
                    fi.recordObservation(FaultInjectionService.TYPE_QUEUE, "backlogSource", "ai_outbox_event:PENDING");
                }
            } catch (Exception e) {
                log.debug("[fault-injection] queue 积压统计失败（暂停消费仍生效）: {}", e.toString());
            }
            return;
        }
        List<Row> rows = jdbc.query("SELECT id, event_id, event_type, aggregate_type, aggregate_id, tenant_id, "
                        + "partition_key, payload::text AS payload FROM ai_outbox_event "
                        + "WHERE status = 'PENDING' ORDER BY id LIMIT :limit FOR UPDATE SKIP LOCKED",
                new MapSqlParameterSource("limit", BATCH_SIZE), (rs, i) -> new Row(
                        rs.getLong("id"), rs.getString("event_id"), rs.getString("event_type"),
                        rs.getString("aggregate_type"), rs.getString("aggregate_id"),
                        rs.getString("tenant_id"), rs.getString("partition_key"), rs.getString("payload")));
        for (Row row : rows) {
            if (row.tenantId() == null || row.tenantId().isBlank()) {
                jdbc.update("UPDATE ai_outbox_event SET status = 'FAILED', last_error = :err WHERE id = :id",
                        new MapSqlParameterSource("id", row.id()).addValue("err", "TENANT_CONTEXT_MISSING"));
                log.warn("[TENANT_ACCESS_DENIED] code=TENANT_CONTEXT_MISSING resource=AiOutboxRelay eventId={} event={}",
                        row.eventId(), row.eventType());
                continue;
            }
            try {
                AiOutboxEnvelope envelope = new AiOutboxEnvelope(row.eventId(), row.eventType(),
                        row.aggregateType(), row.aggregateId(), row.tenantId(), row.partitionKey(),
                        row.payload(), Instant.now());
                TenantHelper.dynamic(row.tenantId(), () -> {
                    publisher.publishEvent(envelope);
                    return null;
                });
                jdbc.update("UPDATE ai_outbox_event SET status = 'PUBLISHED', published_at = NOW(), "
                        + "last_error = NULL WHERE id = :id", new MapSqlParameterSource("id", row.id()));
            } catch (Exception e) {
                String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                if (message.length() > 1000) {
                    message = message.substring(0, 1000);
                }
                jdbc.update("UPDATE ai_outbox_event SET retry_count = retry_count + 1, last_error = :err, "
                                + "status = CASE WHEN retry_count + 1 >= :max THEN 'FAILED' ELSE 'PENDING' END "
                                + "WHERE id = :id",
                        new MapSqlParameterSource("id", row.id()).addValue("err", message)
                                .addValue("max", MAX_RETRY));
                log.warn("Outbox 事件投递失败 id={} event={}: {}", row.id(), row.eventType(), message);
            }
        }
    }

    private record Row(long id, String eventId, String eventType, String aggregateType, String aggregateId,
                       String tenantId, String partitionKey, String payload) {
    }
}
