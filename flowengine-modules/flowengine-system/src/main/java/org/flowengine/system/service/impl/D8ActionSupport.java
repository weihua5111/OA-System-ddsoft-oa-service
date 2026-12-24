package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** D8 内容/社区/问答/考试/知识治理共用的权限校验与事务内 Outbox 事件写入。 */
@Component
@RequiredArgsConstructor
public class D8ActionSupport {

    private final SysEventOutboxMapper outboxMapper;
    private final ObjectMapper objectMapper;

    /** 校验当前用户权限与租户上下文，返回当前租户。 */
    public String requirePermission(String permission) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[D8_UNAUTHENTICATED] 未登录用户不能操作内容治理能力");
        }
        if (!LoginHelper.isSuperAdmin(user.getUserId())
                && (user.getMenuPermission() == null || !user.getMenuPermission().contains(permission))) {
            throw new ServiceException("[D8_FORBIDDEN] 缺少权限: " + permission);
        }
        return TenantIsolationGuard.requireTenantId();
    }

    /** 多权限择一校验与租户上下文校验。 */
    public String requireAnyPermission(String... permissions) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[D8_UNAUTHENTICATED] 未登录用户不能操作内容治理能力");
        }
        boolean allowed = LoginHelper.isSuperAdmin(user.getUserId());
        if (!allowed && user.getMenuPermission() != null) {
            for (String permission : permissions) {
                if (user.getMenuPermission().contains(permission)) {
                    allowed = true;
                    break;
                }
            }
        }
        if (!allowed) {
            throw new ServiceException("[D8_FORBIDDEN] 缺少权限: " + String.join(" 或 ", permissions));
        }
        return TenantIsolationGuard.requireTenantId();
    }

    public Long actorId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception ignored) {
            return 0L;
        }
    }

    /** 事务内写入标准 EventEnvelope 到 Outbox，由事件中继器异步投递。 */
    public void appendEvent(String eventType, String aggregateType, String aggregateId, String tenantId, Object body) {
        String eventId = UUID.randomUUID().toString();
        String trace = MDC.get("traceId");
        String correlationId = trace == null || trace.isBlank() ? UUID.randomUUID().toString() : trace;
        SysEventOutbox box = new SysEventOutbox();
        box.setTenantId(tenantId);
        box.setEventId(eventId);
        box.setEventType(eventType);
        box.setEventVersion("1.0.0");
        box.setAggregateType(aggregateType);
        box.setAggregateId(String.valueOf(aggregateId));
        box.setPayload(writeJson(envelope(eventId, correlationId, eventType, tenantId, aggregateId, body)));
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
            throw new ServiceException("[D8_EVENT_SERIALIZE_FAILED] 事件序列化失败");
        }
    }

    public static Map<String, Object> envelope(String eventType, String tenantId, String aggregateId, Object body) {
        String trace = MDC.get("traceId");
        String correlationId = trace == null || trace.isBlank() ? UUID.randomUUID().toString() : trace;
        return envelope(UUID.randomUUID().toString(), correlationId, eventType, tenantId, aggregateId, body);
    }

    private static Map<String, Object> envelope(String eventId, String correlationId, String eventType,
                                                String tenantId, String aggregateId, Object body) {
        Map<String, Object> env = new LinkedHashMap<>();
        env.put("eventId", eventId);
        env.put("event", eventType);
        env.put("occurredAt", LocalDateTime.now().toString());
        env.put("tenantId", tenantId);
        env.put("aggregateId", aggregateId);
        env.put("correlationId", correlationId);
        env.put("body", body);
        return env;
    }
}
