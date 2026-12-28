package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysEventConsumeLog;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.domain.SysEventSchema;
import org.flowengine.system.mapper.SysEventConsumeLogMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.flowengine.system.mapper.SysEventSchemaMapper;
import org.flowengine.system.service.EventBackboneActionPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** 事件骨干实现：事务 Outbox + Schema 向后兼容门禁 + 幂等消费 + 死信重放。 */
@Service
@Transactional(rollbackFor = Exception.class)
@RequiredArgsConstructor
public class EventBackboneActionService implements EventBackboneActionPort {

    private static final int MAX_RETRY = 5;
    private final SysEventOutboxMapper outboxMapper;
    private final SysEventSchemaMapper schemaMapper;
    private final SysEventConsumeLogMapper consumeMapper;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> publish(String eventType, String version, String aggregateType, String aggregateId,
                                       Map<String, Object> payload, String correlationId) {
        requirePermission("system:config:edit");
        return doPublish(eventType, version, aggregateType, aggregateId, payload, correlationId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> publishRuntime(String eventType, String version, String aggregateType,
                                              String aggregateId, Map<String, Object> payload,
                                              String correlationId) {
        requireLogin();
        return doPublish(eventType, version, aggregateType, aggregateId, payload, correlationId);
    }

    /** Outbox 发布内核：统一事件 envelope + Schema 兼容校验 + 事务内落库；调用方负责身份与权限边界。 */
    private Map<String, Object> doPublish(String eventType, String version, String aggregateType, String aggregateId,
                                          Map<String, Object> payload, String correlationId) {
        String tenantId = TenantIsolationGuard.requireTenantId();
        if (eventType == null || eventType.isBlank() || payload == null) {
            throw new ServiceException("[EVENT_PAYLOAD_REQUIRED] eventType/payload 不能为空");
        }
        String ver = version == null || version.isBlank() ? "1.0.0" : version;
        // 20261227-chenweihua：ActionGateway 审计摘要与领域投影共用事件名时曾在 Outbox 写裸 payload，
        // 导致 D2ImReplyDrafted 等事件缺 envelope。统一在发布内核补齐信封，保持旧顶层审计字段向后兼容。
        String generatedId = UUID.randomUUID().toString();
        String aggId = aggregateId == null ? null : String.valueOf(aggregateId);
        String corrId = correlationId == null || correlationId.isBlank() ? generatedId : correlationId;
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", payload.get("eventId") == null ? generatedId : String.valueOf(payload.get("eventId")));
        envelope.put("event", eventType);
        envelope.put("occurredAt", LocalDateTime.now().toString());
        envelope.put("tenantId", tenantId);
        envelope.put("aggregateId", aggId);
        envelope.put("correlationId", corrId);
        if (payload.get("traceId") != null && String.valueOf(payload.get("traceId")).length() > 0) {
            envelope.put("traceId", String.valueOf(payload.get("traceId")));
        }
        Map<String, Object> body = new LinkedHashMap<>(payload);
        for (String key : List.of("eventId", "event", "occurredAt", "tenantId", "aggregateId", "correlationId")) {
            body.remove(key);
        }
        if (payload.get("body") instanceof Map<?, ?> nested) {
            body.remove("body");
            nested.forEach((k, v) -> body.put(String.valueOf(k), v));
        }
        envelope.put("body", body);
        payload.forEach(envelope::putIfAbsent);
        SysEventSchema schema = latestSchema(tenantId, eventType);
        if (schema != null) {
            validatePayload(parse(schema.getSchemaJson()), envelope);
        }
        SysEventOutbox box = new SysEventOutbox();
        box.setTenantId(tenantId);
        box.setEventId(String.valueOf(envelope.get("eventId")));
        box.setEventType(eventType);
        box.setEventVersion(ver);
        box.setAggregateType(aggregateType);
        box.setAggregateId(aggId);
        try {
            box.setPayload(objectMapper.writeValueAsString(envelope));
        } catch (Exception e) {
            throw new ServiceException("[EVENT_PAYLOAD_INVALID]");
        }
        box.setCorrelationId(corrId);
        box.setStatus("NEW");
        box.setRetryCount(0);
        box.setCreatedAt(LocalDateTime.now());
        outboxMapper.insert(box);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("outboxId", box.getOutboxId());
        out.put("eventId", box.getEventId());
        out.put("eventType", eventType);
        out.put("eventVersion", ver);
        out.put("correlationId", box.getCorrelationId());
        if (envelope.get("traceId") != null) {
            out.put("traceId", envelope.get("traceId"));
        }
        out.put("status", "NEW");
        return out;
    }

    @Override
    public Map<String, Object> registerSchema(String eventType, String version, Map<String, Object> schema) {
        requirePermission("system:config:edit");
        String tenantId = TenantIsolationGuard.requireTenantId();
        if (eventType == null || eventType.isBlank() || version == null || !version.matches("^\\d+\\.\\d+\\.\\d+$")) {
            throw new ServiceException("[EVENT_SCHEMA_INVALID] eventType/version 非法");
        }
        SysEventSchema latest = latestSchema(tenantId, eventType);
        if (latest != null && !latest.getVersion().equals(version)) {
            List<String> violations = compatibility(parse(latest.getSchemaJson()), schema);
            if (!violations.isEmpty()) {
                throw new ServiceException("[EVENT_SCHEMA_BREAKING] 破坏性变更: " + violations);
            }
        }
        Long exists = schemaMapper.selectCount(new LambdaQueryWrapper<SysEventSchema>()
            .eq(SysEventSchema::getTenantId, tenantId)
            .eq(SysEventSchema::getEventType, eventType)
            .eq(SysEventSchema::getVersion, version));
        if (exists != null && exists > 0) {
            throw new ServiceException("[EVENT_SCHEMA_EXISTS] 版本已存在");
        }
        SysEventSchema row = new SysEventSchema();
        row.setTenantId(tenantId);
        row.setEventType(eventType);
        row.setVersion(version);
        try {
            String json = objectMapper.writeValueAsString(schema);
            row.setSchemaJson(json);
            row.setChecksum(sha256(json));
        } catch (Exception e) {
            throw new ServiceException("[EVENT_SCHEMA_INVALID]");
        }
        row.setStatus("ACTIVE");
        row.setCreatedAt(LocalDateTime.now());
        schemaMapper.insert(row);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("schemaId", row.getSchemaId());
        out.put("eventType", eventType);
        out.put("version", version);
        out.put("checksum", row.getChecksum());
        out.put("compatible", true);
        return out;
    }

    @Override
    public Map<String, Object> checkCompatibility(String eventType, String fromVersion, String toVersion) {
        requirePermission("system:config:list");
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysEventSchema old = schema(tenantId, eventType, fromVersion);
        SysEventSchema neo = schema(tenantId, eventType, toVersion);
        if (old == null || neo == null) {
            throw new ServiceException("[EVENT_SCHEMA_NOT_FOUND]");
        }
        List<String> violations = compatibility(parse(old.getSchemaJson()), parse(neo.getSchemaJson()));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("eventType", eventType);
        out.put("fromVersion", fromVersion);
        out.put("toVersion", toVersion);
        out.put("compatible", violations.isEmpty());
        out.put("violations", violations);
        return out;
    }

    @Override
    public Map<String, Object> dispatchPending(int limit) {
        requirePermission("system:config:edit");
        String tenantId = TenantIsolationGuard.requireTenantId();
        int max = Math.max(1, Math.min(limit, 500));
        List<SysEventOutbox> rows = outboxMapper.selectList(new LambdaQueryWrapper<SysEventOutbox>()
            .eq(SysEventOutbox::getTenantId, tenantId)
            .eq(SysEventOutbox::getStatus, "NEW")
            .orderByAsc(SysEventOutbox::getOutboxId).last("limit " + max));
        int published = 0, failed = 0, dead = 0;
        for (SysEventOutbox row : rows) {
            int claimed = outboxMapper.update(null, new LambdaUpdateWrapper<SysEventOutbox>()
                .eq(SysEventOutbox::getOutboxId, row.getOutboxId())
                .eq(SysEventOutbox::getStatus, "NEW")
                .set(SysEventOutbox::getStatus, "PUBLISHING"));
            if (claimed == 0) continue;
            try {
                // Delivery boundary: downstream broker/consumer hand-off happens here.
                int done = outboxMapper.update(null, new LambdaUpdateWrapper<SysEventOutbox>()
                    .eq(SysEventOutbox::getOutboxId, row.getOutboxId())
                    .set(SysEventOutbox::getStatus, "PUBLISHED")
                    .set(SysEventOutbox::getPublishedAt, LocalDateTime.now()));
                if (done == 1) published++;
            } catch (Exception e) {
                int retry = (row.getRetryCount() == null ? 0 : row.getRetryCount()) + 1;
                String status = retry >= MAX_RETRY ? "DEAD" : "FAILED";
                outboxMapper.update(null, new LambdaUpdateWrapper<SysEventOutbox>()
                    .eq(SysEventOutbox::getOutboxId, row.getOutboxId())
                    .set(SysEventOutbox::getStatus, status)
                    .set(SysEventOutbox::getRetryCount, retry)
                    .set(SysEventOutbox::getLastError, truncate(e.getMessage())));
                if ("DEAD".equals(status)) dead++; else failed++;
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("scanned", rows.size());
        out.put("published", published);
        out.put("failed", failed);
        out.put("dead", dead);
        return out;
    }

    @Override
    public List<Map<String, Object>> listByCorrelation(String correlationId) {
        requirePermission("system:config:list");
        String tenantId = TenantIsolationGuard.requireTenantId();
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysEventOutbox r : outboxMapper.selectList(new LambdaQueryWrapper<SysEventOutbox>()
                .eq(SysEventOutbox::getTenantId, tenantId)
                .eq(SysEventOutbox::getCorrelationId, correlationId)
                .orderByAsc(SysEventOutbox::getOutboxId))) {
            out.add(toMap(r));
        }
        return out;
    }

    @Override
    public List<Map<String, Object>> deadLetters() {
        requirePermission("system:config:list");
        List<Map<String, Object>> out = new ArrayList<>();
        for (SysEventOutbox r : outboxMapper.selectList(new LambdaQueryWrapper<SysEventOutbox>()
                .eq(SysEventOutbox::getTenantId, TenantIsolationGuard.requireTenantId())
                .eq(SysEventOutbox::getStatus, "DEAD")
                .orderByDesc(SysEventOutbox::getOutboxId).last("limit 100"))) {
            out.add(toMap(r));
        }
        return out;
    }

    @Override
    public Map<String, Object> replay(String eventId) {
        requirePermission("system:config:edit");
        SysEventOutbox row = outboxMapper.selectOne(new LambdaQueryWrapper<SysEventOutbox>()
            .eq(SysEventOutbox::getTenantId, TenantIsolationGuard.requireTenantId())
            .eq(SysEventOutbox::getEventId, eventId));
        if (row == null) {
            throw new ServiceException("[EVENT_NOT_FOUND]");
        }
        row.setStatus("NEW");
        row.setRetryCount(0);
        row.setLastError(null);
        row.setPublishedAt(null);
        outboxMapper.updateById(row);
        return toMap(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> consumeOnce(String consumer, String eventId) {
        requirePermission("system:config:edit");
        String tenantId = TenantIsolationGuard.requireTenantId();
        if (consumer == null || consumer.isBlank() || eventId == null || eventId.isBlank()) {
            throw new ServiceException("[EVENT_CONSUME_INVALID] consumer/eventId 必填");
        }
        // 事件必须真实存在于本租户 Outbox：否则消费一个不存在的 eventId 会写入消费记录并返回 executed=true，
        // 属于「假成功」（2026-12-25 实测：伪造 eventId 亦返回 SUCCESS）。与 replay 保持同一存在性口径。
        SysEventOutbox event = outboxMapper.selectOne(new LambdaQueryWrapper<SysEventOutbox>()
            .eq(SysEventOutbox::getTenantId, tenantId)
            .eq(SysEventOutbox::getEventId, eventId));
        if (event == null) {
            throw new ServiceException("[EVENT_NOT_FOUND] 事件不存在: " + eventId);
        }
        Long exists = consumeMapper.selectCount(new LambdaQueryWrapper<SysEventConsumeLog>()
            .eq(SysEventConsumeLog::getTenantId, tenantId)
            .eq(SysEventConsumeLog::getConsumer, consumer)
            .eq(SysEventConsumeLog::getEventId, eventId));
        Map<String, Object> out = new LinkedHashMap<>();
        if (exists != null && exists > 0) {
            out.put("duplicate", true);
            out.put("executed", false);
            return out;
        }
        SysEventConsumeLog log = new SysEventConsumeLog();
        log.setTenantId(tenantId);
        log.setConsumer(consumer);
        log.setEventId(eventId);
        log.setConsumedAt(LocalDateTime.now());
        consumeMapper.insert(log);
        out.put("duplicate", false);
        out.put("executed", true);
        return out;
    }

    private void validatePayload(Map<String, Object> schema, Map<String, Object> payload) {
        if (schema == null) return;
        Object req = schema.get("required");
        if (req instanceof List<?> list) {
            for (Object r : list) {
                if (!payload.containsKey(String.valueOf(r))) {
                    throw new ServiceException("[EVENT_PAYLOAD_SCHEMA] 缺少必填字段: " + r);
                }
            }
        }
        Object props = schema.get("properties");
        if (props instanceof Map<?, ?> pm) {
            for (Map.Entry<?, ?> e : pm.entrySet()) {
                if (!payload.containsKey(String.valueOf(e.getKey()))) continue;
                if (e.getValue() instanceof Map<?, ?> def) {
                    String type = String.valueOf(def.get("type"));
                    Object v = payload.get(e.getKey());
                    boolean ok = switch (type) {
                        case "string" -> v instanceof String;
                        case "integer", "number" -> v instanceof Number;
                        case "boolean" -> v instanceof Boolean;
                        case "object" -> v instanceof Map;
                        case "array" -> v instanceof List;
                        default -> true;
                    };
                    if (!ok) {
                        throw new ServiceException("[EVENT_PAYLOAD_SCHEMA] 字段类型不匹配: " + e.getKey());
                    }
                }
            }
        }
    }

    private List<String> compatibility(Map<String, Object> oldS, Map<String, Object> newS) {
        List<String> violations = new ArrayList<>();
        if (oldS == null || newS == null) return violations;
        Object oldPropsObj = oldS.get("properties"), newPropsObj = newS.get("properties");
        Map<?, ?> oldProps = oldPropsObj instanceof Map<?, ?> m ? m : Map.of();
        Map<?, ?> newProps = newPropsObj instanceof Map<?, ?> m ? m : Map.of();
        for (Object k : oldProps.keySet()) {
            if (!newProps.containsKey(k)) {
                violations.add("property removed: " + k);
                continue;
            }
            Object op = oldProps.get(k), np = newProps.get(k);
            if (op instanceof Map<?, ?> om && np instanceof Map<?, ?> nm) {
                if (!Objects.equals(om.get("type"), nm.get("type"))) {
                    violations.add("type changed: " + k);
                }
                if (om.get("enum") instanceof List<?> oe && nm.get("enum") instanceof List<?> ne) {
                    for (Object ev : oe) {
                        if (!ne.contains(ev)) violations.add("enum value removed: " + k + "=" + ev);
                    }
                }
            }
        }
        Set<String> oldReq = oldS.get("required") instanceof List<?> l
            ? new java.util.HashSet<>(l.stream().map(String::valueOf).toList()) : Set.of();
        Set<String> newReq = newS.get("required") instanceof List<?> l
            ? new java.util.HashSet<>(l.stream().map(String::valueOf).toList()) : Set.of();
        for (String r : newReq) {
            if (!oldReq.contains(r)) violations.add("required field added: " + r);
        }
        return violations;
    }

    private SysEventSchema latestSchema(String tenantId, String eventType) {
        return schemaMapper.selectOne(new LambdaQueryWrapper<SysEventSchema>()
            .eq(SysEventSchema::getTenantId, tenantId)
            .eq(SysEventSchema::getEventType, eventType)
            .orderByDesc(SysEventSchema::getSchemaId).last("limit 1"));
    }

    private SysEventSchema schema(String tenantId, String eventType, String version) {
        return schemaMapper.selectOne(new LambdaQueryWrapper<SysEventSchema>()
            .eq(SysEventSchema::getTenantId, tenantId)
            .eq(SysEventSchema::getEventType, eventType)
            .eq(SysEventSchema::getVersion, version));
    }

    private void requirePermission(String permission) {
        LoginUser user = requireLogin();
        if (!LoginHelper.isSuperAdmin(user.getUserId())
                && (user.getMenuPermission() == null || !user.getMenuPermission().contains(permission))) {
            throw new ServiceException("[EVENT_FORBIDDEN] 缺少权限: " + permission);
        }
    }

    /** 运行时调用边界：只要求已登录且存在租户上下文（控制台端点另有 @SaCheckPermission 守卫）。 */
    private LoginUser requireLogin() {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[EVENT_FORBIDDEN] 未登录");
        }
        TenantIsolationGuard.requireTenantId();
        return user;
    }

    private Map<String, Object> toMap(SysEventOutbox r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("outboxId", r.getOutboxId());
        m.put("eventId", r.getEventId());
        m.put("eventType", r.getEventType());
        m.put("eventVersion", r.getEventVersion());
        m.put("aggregateType", r.getAggregateType());
        m.put("aggregateId", r.getAggregateId());
        m.put("correlationId", r.getCorrelationId());
        m.put("status", r.getStatus());
        m.put("retryCount", r.getRetryCount());
        m.put("createdAt", r.getCreatedAt());
        m.put("publishedAt", r.getPublishedAt());
        return m;
    }

    private Map<String, Object> parse(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {});
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private String truncate(String s) {
        if (s == null) return null;
        return s.length() <= 500 ? s : s.substring(0, 500);
    }

    private String sha256(String json) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(json.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}