package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** D3 流程/表单/低代码/文档治理共用的权限校验、租户隔离与事务内 Outbox 事件写入。 */
@Component
public class D3ActionSupport {

    private final SysEventOutboxMapper outboxMapper;
    private final ObjectMapper objectMapper;
    private final java.util.function.Supplier<LoginUser> loginUserSupplier;
    private final java.util.function.Supplier<String> tenantIdSupplier;
    private final java.util.function.Predicate<Long> superAdminPredicate;

    @Autowired
    public D3ActionSupport(SysEventOutboxMapper outboxMapper, ObjectMapper objectMapper) {
        this(outboxMapper, objectMapper, LoginHelper::getLoginUser, TenantIsolationGuard::requireTenantId,
                LoginHelper::isSuperAdmin);
    }

    /** 可注入身份源构造器：生产默认走 SaToken/Tenant 静态上下文，测试/异步任务可显式绑定。 */
    public D3ActionSupport(SysEventOutboxMapper outboxMapper, ObjectMapper objectMapper,
                           java.util.function.Supplier<LoginUser> loginUserSupplier,
                           java.util.function.Supplier<String> tenantIdSupplier,
                           java.util.function.Predicate<Long> superAdminPredicate) {
        this.outboxMapper = outboxMapper;
        this.objectMapper = objectMapper;
        this.loginUserSupplier = loginUserSupplier;
        this.tenantIdSupplier = tenantIdSupplier;
        this.superAdminPredicate = superAdminPredicate;
    }

    public String requirePermission(String permission) {
        LoginUser user = loginUserSupplier.get();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[D3_UNAUTHENTICATED] 未登录用户不能操作流程治理能力");
        }
        if (!superAdminPredicate.test(user.getUserId())
                && (user.getMenuPermission() == null || !user.getMenuPermission().contains(permission))) {
            throw new ServiceException("[D3_FORBIDDEN] 缺少权限: " + permission);
        }
        String tenantId = tenantIdSupplier.get();
        if (tenantId == null || tenantId.isBlank()) {
            throw new ServiceException("[TENANT_CONTEXT_MISSING] 缺少租户上下文，已拒绝访问");
        }
        return tenantId;
    }

    public Long actorId() {
        LoginUser user = loginUserSupplier.get();
        return user == null ? null : user.getUserId();
    }

    public void appendEvent(String eventType, String aggregateType, String aggregateId, String tenantId, Object body) {
        // 经 Action 网关执行时由网关统一经 Event Backbone 发布真实领域事件（避免双写 Outbox 或误发其它分支事件）；
        // 非网关路径（经典 REST / 直接单测）上下文未开启，保持直写 Outbox 行为。
        if (ActionGatewayExecutionScope.capture(eventType, aggregateType, aggregateId, tenantId, body)) {
            return;
        }
        String eventId = UUID.randomUUID().toString();
        String trace = MDC.get("traceId");
        String traceId = trace == null || trace.isBlank() ? UUID.randomUUID().toString() : trace;
        String correlationId = traceId;
        Map<String, Object> env = new LinkedHashMap<>();
        env.put("eventId", eventId);
        env.put("event", eventType);
        env.put("occurredAt", LocalDateTime.now().toString());
        env.put("tenantId", tenantId);
        env.put("aggregateId", aggregateId);
        env.put("correlationId", correlationId);
        env.put("traceId", traceId);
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
        outboxMapper.insertJsonb(box);
    }

    public void requireNonBlank(String value, String code, String message) {
        if (value == null || value.isBlank()) {
            throw new ServiceException("[" + code + "] " + message);
        }
    }

    public String clean(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    public JsonNode parseJson(String json) {
        try {
            JsonNode node = objectMapper.readTree(json == null || json.isBlank() ? "{}" : json);
            return node == null ? objectMapper.createObjectNode() : node;
        } catch (Exception e) {
            throw new ServiceException("[D3_JSON_INVALID] JSON 解析失败");
        }
    }

    public String toJson(Object value) {
        return writeJson(value);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new ServiceException("[D3_EVENT_SERIALIZE_FAILED] 事件序列化失败");
        }
    }
}
