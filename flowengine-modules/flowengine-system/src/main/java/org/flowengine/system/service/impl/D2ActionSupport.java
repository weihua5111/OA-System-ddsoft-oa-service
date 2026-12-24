package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD2AiProjectionMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.flowengine.system.service.D2BusinessDelegate;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** D2 真双轨支撑：权限/租户闸门、AI 侧幂等投影、Outbox 事件与委派转发。 */
@Component
@RequiredArgsConstructor
public class D2ActionSupport {

    private final SysEventOutboxMapper outboxMapper;
    private final SysD2AiProjectionMapper projectionMapper;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<D2BusinessDelegate> delegateProvider;

    public String requirePermission(String permission) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[D2_UNAUTHENTICATED] 未登录用户不能操作协同办公能力");
        }
        if (!LoginHelper.isSuperAdmin(user.getUserId())
                && (user.getMenuPermission() == null || !user.getMenuPermission().contains(permission))) {
            throw new ServiceException("[D2_FORBIDDEN] 缺少权限: " + permission);
        }
        return TenantIsolationGuard.requireTenantId();
    }

    public Long actorId() {
        return LoginHelper.getUserId();
    }

    /** 幂等投影命中判断：同一 (租户, request_key) 已执行过则返回既有投影。 */
    public SysD2AiProjection findReplay(String tenantId, String requestKey) {
        if (requestKey == null || requestKey.isBlank()) {
            return null;
        }
        return projectionMapper.selectOne(new LambdaQueryWrapper<SysD2AiProjection>()
                .eq(SysD2AiProjection::getTenantId, tenantId)
                .eq(SysD2AiProjection::getRequestKey, requestKey)
                .last("LIMIT 1"));
    }

    /** 记录一次 AI 侧投影（幂等键唯一约束兜底并发重复提交）。 */
    public SysD2AiProjection record(String tenantId, Long actorId, String action,
                                    String bizRef, String payloadJson, String requestKey) {
        SysD2AiProjection row = new SysD2AiProjection();
        row.setTenantId(tenantId);
        row.setActorId(actorId);
        row.setAction(action);
        row.setBizRef(bizRef);
        row.setStatus("APPLIED");
        row.setPayloadJson(payloadJson == null || payloadJson.isBlank() ? "{}" : payloadJson);
        row.setRequestKey(requestKey == null || requestKey.isBlank() ? null : requestKey);
        row.setCreatedAt(LocalDateTime.now());
        projectionMapper.insert(row);
        return row;
    }

    /** 委派到既有确定性领域服务；未装配时显式失败，不允许静默降级为直写。 */
    public Map<String, Object> delegate(String action, String tenantId, Long actorId, Map<String, Object> args) {
        D2BusinessDelegate delegate = delegateProvider.getIfAvailable();
        if (delegate == null) {
            throw new ServiceException("[D2_DELEGATE_NOT_WIRED] 业务委派未装配: " + action);
        }
        return delegate.execute(action, tenantId, actorId, args);
    }

    /** 合并委派结果与 AI 幂等投影标记，作为统一响应。 */
    public Map<String, Object> result(Map<String, Object> delegated, SysD2AiProjection projection, boolean idempotent) {
        Map<String, Object> out = delegated == null ? new LinkedHashMap<>() : new LinkedHashMap<>(delegated);
        out.put("success", true);
        out.put("idempotent", idempotent);
        out.put("projectionId", projection == null ? null : projection.getId());
        return out;
    }

    public void appendEvent(String eventType, String aggregateType, String aggregateId, String tenantId, Object body) {
        String eventId = UUID.randomUUID().toString();
        String trace = MDC.get("traceId");
        String correlationId = trace == null || trace.isBlank() ? UUID.randomUUID().toString() : trace;
        Map<String, Object> env = new LinkedHashMap<>();
        env.put("eventId", eventId);
        env.put("event", eventType);
        env.put("occurredAt", LocalDateTime.now().toString());
        env.put("tenantId", tenantId);
        env.put("aggregateId", aggregateId);
        env.put("correlationId", correlationId);
        env.put("body", body);
        SysEventOutbox box = new SysEventOutbox();
        box.setTenantId(tenantId);
        box.setEventId(eventId);
        box.setEventType(eventType);
        box.setEventVersion("1.0.0");
        box.setAggregateType(aggregateType);
        box.setAggregateId(aggregateId);
        box.setPayload(writeJson(env));
        box.setCorrelationId(correlationId);
        box.setStatus("NEW");
        box.setRetryCount(0);
        box.setCreatedAt(LocalDateTime.now());
        outboxMapper.insert(box);
    }

    public String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new ServiceException("[D2_EVENT_SERIALIZE_FAILED] 事件序列化失败");
        }
    }

    public Map<String, Object> readJson(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    /** 校验任意 JSON 文本（对象/数组/标量）是否合法。 */
    public boolean isValidJson(String json) {
        if (json == null || json.isBlank()) {
            return true;
        }
        try {
            return objectMapper.readTree(json) != null;
        } catch (Exception e) {
            return false;
        }
    }

    public void requireNonBlank(String value, String code, String message) {
        if (value == null || value.isBlank()) {
            throw new ServiceException("[" + code + "] " + message);
        }
    }
}
