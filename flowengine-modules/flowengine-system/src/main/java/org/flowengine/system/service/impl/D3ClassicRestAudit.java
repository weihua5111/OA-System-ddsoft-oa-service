package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.service.EventBackboneActionPort;
import org.slf4j.MDC;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 经典 REST 渠道 D3 治理写端点审计（B-12 双路径同源）。
 *
 * <p>与 Action 网关渠道（{@link ActionGatewayActionService}）写同一审计账本
 * {@link D3AuditTrailService}，字段名对齐（actionVersion/risk/capabilityType/requestKey/input/
 * after/outcome/actorRole），仅渠道元数据不同（channel=CLASSIC_REST、caller=classic-rest）。
 * 调用方必须处于业务事务内：审计写失败直接抛出，让业务写入与审计整体回滚。
 */
public final class D3ClassicRestAudit {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String CHANNEL = "CLASSIC_REST";
    private static final String CALLER = "classic-rest";
    private static final String ACTION_VERSION = "1.0.0";

    private D3ClassicRestAudit() {
    }

    /**
     * 记录一次经典 REST 写端点成功审计。
     *
     * @return 审计 ID；auditTrail 未装配（单测直接 new Controller）时返回 null 并跳过写入
     */
    public static String recordSuccess(D3AuditTrailService auditTrail, String actionCode, String risk,
                                       String capabilityType, String requestKey, Map<String, Object> input,
                                       Object output, long durationMs) {
        if (auditTrail == null) {
            return null;
        }
        String tenantId = TenantIsolationGuard.requireTenantId();
        Long userId = LoginHelper.getUserId();
        String traceId = resolveTraceId(requestKey);
        Map<String, Object> inputMap = input == null ? new LinkedHashMap<>() : input;
        String paramsDigest = sha256(toJson(inputMap));
        String resultDigest = sha256(toJson(output == null ? new LinkedHashMap<>() : output));
        Map<String, Object> extraDetail = new LinkedHashMap<>();
        extraDetail.put("actionVersion", ACTION_VERSION);
        extraDetail.put("risk", risk);
        extraDetail.put("capabilityType", capabilityType);
        extraDetail.put("requestKey", requestKey);
        extraDetail.put("input", inputMap);
        extraDetail.put("before", null);
        extraDetail.put("after", output);
        extraDetail.put("diff", List.of());
        extraDetail.put("outcome", "SUCCESS");
        extraDetail.put("actorRole", "classic");
        return auditTrail.record(tenantId, actionCode, traceId, userId, CHANNEL, CALLER,
                null, null, null, paramsDigest, resultDigest, true,
                (int) Math.min(Integer.MAX_VALUE, Math.max(0L, durationMs)),
                null, null, false, extraDetail);
    }

    /**
     * 经典 REST 渠道当前 traceId：优先 MDC（与 {@link #recordSuccess} 回退口径一致），否则新生成 UUID。
     */
    public static String currentTraceId() {
        return resolveTraceId(null);
    }

    /**
     * 构造与 Action 网关渠道 {@code ActionGatewayActionService#publishActionEvents} 对齐的声明事件 payload：
     * 语义字段（action/version/risk/tenantId/actorId）一致，渠道元数据（caller/agent/requestKey/traceId/
     * paramsDigest/resultDigest）由各渠道如实填入。
     */
    public static Map<String, Object> buildActionEventPayload(String actionCode, String risk, String tenantId,
                                                               Long userId, String caller, boolean agent,
                                                               String requestKey, String traceId,
                                                               Map<String, Object> input, Object output) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("action", actionCode);
        payload.put("version", ACTION_VERSION);
        payload.put("risk", risk);
        payload.put("tenantId", tenantId);
        payload.put("actorId", userId);
        payload.put("caller", caller);
        payload.put("agent", agent);
        payload.put("requestKey", requestKey);
        payload.put("traceId", traceId);
        payload.put("paramsDigest", sha256(toJson(input == null ? new LinkedHashMap<>() : input)));
        payload.put("resultDigest", sha256(toJson(output == null ? new LinkedHashMap<>() : output)));
        return payload;
    }

    /**
     * 经 Event Backbone 在业务事务内发布经典渠道声明事件；发布失败抛 {@link ServiceException} 触发整体回滚（与 B-09 一致）。
     *
     * @return 发布后的 eventId；eventBackbone 未装配时返回 null 并跳过
     */
    public static String publishDeclaredEvent(EventBackboneActionPort eventBackbone, String eventType,
                                              String version, String aggregateType, String aggregateId,
                                              Map<String, Object> payload, String correlationId) {
        if (eventBackbone == null) {
            return null;
        }
        try {
            Map<String, Object> published = eventBackbone.publishRuntime(
                    eventType, version, aggregateType, aggregateId, payload, correlationId);
            if (published == null || published.get("eventId") == null) {
                return null;
            }
            return String.valueOf(published.get("eventId"));
        } catch (Exception e) {
            throw new ServiceException("[ACTION_EVENT_PUBLISH_FAILED] 事件发布失败 " + eventType + ": "
                    + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
        }
    }

    private static String resolveTraceId(String requestKey) {
        if (requestKey != null && !requestKey.isBlank()) {
            return requestKey;
        }
        String mdcTraceId = MDC.get("traceId");
        if (mdcTraceId != null && !mdcTraceId.isBlank()) {
            return mdcTraceId;
        }
        return UUID.randomUUID().toString();
    }

    private static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("[AUDIT_SERIALIZE_FAILED] 经典渠道审计数据序列化失败", e);
        }
    }

    private static String sha256(String input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
