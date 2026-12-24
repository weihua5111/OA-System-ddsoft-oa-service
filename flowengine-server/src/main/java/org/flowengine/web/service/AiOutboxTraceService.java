package org.flowengine.web.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/** Outbox 事件追踪与重放服务（E-TRACE）。 */
@Service
public class AiOutboxTraceService {

    private final NamedParameterJdbcTemplate jdbc;

    public AiOutboxTraceService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Map<String, Object>> listEvents(String tenantId, String aggregateType, String aggregateId, int limit) {
        String tenant = tenantId == null || tenantId.isBlank() ? TenantHelper.getTenantIdOrDefault() : tenantId;
        String type = aggregateType == null || aggregateType.isBlank() ? "CollabTask" : aggregateType.trim();
        int lim = Math.min(Math.max(limit, 1), 200);
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("tenant", tenant)
                .addValue("type", type)
                .addValue("aggregateId", aggregateId == null ? null : aggregateId.trim())
                .addValue("limit", lim);
        return jdbc.query("SELECT id, event_id::text AS event_id, event_type, aggregate_type, aggregate_id, "
                        + "tenant_id, partition_key, payload::text AS payload, status, retry_count, last_error, "
                        + "created_at, published_at FROM ai_outbox_event WHERE tenant_id = :tenant "
                        + "AND aggregate_type = :type AND (:aggregateId IS NULL OR aggregate_id = :aggregateId) "
                        + "ORDER BY id DESC LIMIT :limit", params, (rs, i) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getLong("id"));
                    row.put("eventId", rs.getString("event_id"));
                    row.put("eventType", rs.getString("event_type"));
                    row.put("aggregateType", rs.getString("aggregate_type"));
                    row.put("aggregateId", rs.getString("aggregate_id"));
                    row.put("tenantId", rs.getString("tenant_id"));
                    row.put("partitionKey", rs.getString("partition_key"));
                    row.put("payload", rs.getString("payload"));
                    row.put("status", rs.getString("status"));
                    row.put("retryCount", rs.getInt("retry_count"));
                    row.put("lastError", rs.getString("last_error"));
                    row.put("createdAt", rs.getTimestamp("created_at"));
                    row.put("publishedAt", rs.getTimestamp("published_at"));
                    return row;
                });
    }

    /** 将已投递或失败事件重新置为 PENDING，由中继器重放；返回是否命中记录。 */
    public boolean replay(String tenantId, String eventId) {
        String tenant = tenantId == null || tenantId.isBlank() ? TenantHelper.getTenantIdOrDefault() : tenantId;
        int updated = jdbc.update("UPDATE ai_outbox_event SET status = 'PENDING', retry_count = 0, "
                        + "published_at = NULL, last_error = NULL WHERE event_id = CAST(:eventId AS uuid) "
                        + "AND tenant_id = :tenant AND status IN ('PUBLISHED', 'FAILED')",
                new MapSqlParameterSource("eventId", eventId).addValue("tenant", tenant));
        return updated > 0;
    }
}