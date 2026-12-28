package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** D3ActionSupport 权限/租户校验、参数清洗、JSON 与 Outbox 事件写入边界单测。 */
@Tag("dev")
@Tag("local")
class D3ActionSupportTest {

    private final SysEventOutboxMapper outboxMapper = mock(SysEventOutboxMapper.class);
    private final ObjectMapper objectMapper = new ObjectMapper();

    private static LoginUser user(Long id, Set<String> perms) {
        LoginUser u = new LoginUser();
        u.setUserId(id);
        u.setTenantId("000000");
        u.setMenuPermission(perms);
        return u;
    }

    private D3ActionSupport support(Supplier<LoginUser> login, Supplier<String> tenant, boolean superAdmin) {
        return new D3ActionSupport(outboxMapper, objectMapper, login, tenant, id -> superAdmin);
    }

    @Test
    void requirePermissionRejectsUnauthenticatedForbiddenAndMissingTenant() {
        D3ActionSupport noUser = support(() -> null, () -> "000000", false);
        ServiceException unauth = assertThrows(ServiceException.class,
                () -> noUser.requirePermission("workflow:step:edit"));
        assertTrue(unauth.getMessage().contains("D3_UNAUTHENTICATED"));

        D3ActionSupport npeUser = support(() -> new LoginUser(), () -> "000000", false);
        ServiceException noId = assertThrows(ServiceException.class,
                () -> npeUser.requirePermission("workflow:step:edit"));
        assertTrue(noId.getMessage().contains("D3_UNAUTHENTICATED"));

        D3ActionSupport noPerm = support(() -> user(7L, Set.of("other:perm")), () -> "000000", false);
        ServiceException forbidden = assertThrows(ServiceException.class,
                () -> noPerm.requirePermission("workflow:step:edit"));
        assertTrue(forbidden.getMessage().contains("D3_FORBIDDEN"));

        D3ActionSupport nullPerm = support(() -> user(7L, null), () -> "000000", false);
        ServiceException forbiddenNull = assertThrows(ServiceException.class,
                () -> nullPerm.requirePermission("workflow:step:edit"));
        assertTrue(forbiddenNull.getMessage().contains("D3_FORBIDDEN"));

        D3ActionSupport noTenant = support(() -> user(7L, Set.of("workflow:step:edit")), () -> "  ", false);
        ServiceException missingTenant = assertThrows(ServiceException.class,
                () -> noTenant.requirePermission("workflow:step:edit"));
        assertTrue(missingTenant.getMessage().contains("TENANT_CONTEXT_MISSING"));

        D3ActionSupport nullTenant = support(() -> user(7L, Set.of("workflow:step:edit")), () -> null, false);
        ServiceException missingNullTenant = assertThrows(ServiceException.class,
                () -> nullTenant.requirePermission("workflow:step:edit"));
        assertTrue(missingNullTenant.getMessage().contains("TENANT_CONTEXT_MISSING"));
    }

    @Test
    void requirePermissionAllowsExplicitPermissionAndSuperAdmin() {
        D3ActionSupport allowed = support(
                () -> user(7L, Set.of("workflow:step:edit")), () -> "000000", false);
        assertEquals("000000", allowed.requirePermission("workflow:step:edit"));

        D3ActionSupport admin = support(() -> user(1L, Set.of()), () -> "000000", true);
        assertEquals("000000", admin.requirePermission("workflow:step:edit"));
        verifyNoInteractions(outboxMapper);
    }

    @Test
    void actorIdReturnsNullWhenNoLoginUser() {
        D3ActionSupport noUser = support(() -> null, () -> "000000", false);
        assertNull(noUser.actorId());
        D3ActionSupport withUser = support(() -> user(9L, Set.of()), () -> "000000", false);
        assertEquals(9L, withUser.actorId());
    }

    @Test
    void requireNonBlankRejectsNullAndBlankWithCode() {
        D3ActionSupport s = support(() -> user(1L, Set.of()), () -> "000000", false);
        ServiceException nullEx = assertThrows(ServiceException.class,
                () -> s.requireNonBlank(null, "D3_PARAM_INVALID", "不能为空"));
        assertTrue(nullEx.getMessage().contains("D3_PARAM_INVALID"));
        ServiceException blankEx = assertThrows(ServiceException.class,
                () -> s.requireNonBlank("   ", "D3_PARAM_INVALID", "不能为空"));
        assertTrue(blankEx.getMessage().contains("D3_PARAM_INVALID"));
        s.requireNonBlank("ok", "D3_PARAM_INVALID", "不能为空");
    }

    @Test
    void cleanHandlesNullTrimAndTruncation() {
        D3ActionSupport s = support(() -> user(1L, Set.of()), () -> "000000", false);
        assertEquals("", s.clean(null, 10));
        assertEquals("abc", s.clean("  abc  ", 10));
        assertEquals("abc", s.clean("abcdef", 3));
    }

    @Test
    void parseJsonHandlesNullBlankValidAndInvalid() {
        D3ActionSupport s = support(() -> user(1L, Set.of()), () -> "000000", false);
        JsonNode empty = s.parseJson(null);
        assertTrue(empty.isObject());
        assertTrue(s.parseJson("  ").isObject());
        assertEquals("v", s.parseJson("{\"k\":\"v\"}").get("k").asText());
        ServiceException invalid = assertThrows(ServiceException.class, () -> s.parseJson("{not-json"));
        assertTrue(invalid.getMessage().contains("D3_JSON_INVALID"));
    }

    @Test
    void toJsonAndAppendEventWriteCompleteOutboxEnvelope() {
        D3ActionSupport s = support(() -> user(1L, Set.of()), () -> "000000", false);
        assertEquals("{\"k\":\"v\"}", s.toJson(Map.of("k", "v")));

        s.appendEvent("D3WorkflowModelSaved", "D3WorkflowModel", "10", "000000", Map.of("id", 10));

        ArgumentCaptor<SysEventOutbox> captor = ArgumentCaptor.forClass(SysEventOutbox.class);
        verify(outboxMapper).insertJsonb(captor.capture());
        SysEventOutbox box = captor.getValue();
        assertEquals("D3WorkflowModelSaved", box.getEventType());
        assertEquals("D3WorkflowModel", box.getAggregateType());
        assertEquals("10", box.getAggregateId());
        assertEquals("000000", box.getTenantId());
        assertEquals("NEW", box.getStatus());
        assertEquals(0, box.getRetryCount());
        assertTrue(box.getPayload().contains("\"event\":\"D3WorkflowModelSaved\""));
        assertTrue(box.getPayload().contains("\"aggregateId\":\"10\""));
    }

    @Test
    void appendEventUsesMdcTraceIdWhenPresent() {
        D3ActionSupport s = support(() -> user(1L, Set.of()), () -> "000000", false);
        AtomicReference<String> trace = new AtomicReference<>("trace-test-1");
        org.slf4j.MDC.put("traceId", trace.get());
        try {
            s.appendEvent("D3WorkflowInstanceStarted", "D3WorkflowInstance", "11", "000000", Map.of());
        } finally {
            org.slf4j.MDC.remove("traceId");
        }
        ArgumentCaptor<SysEventOutbox> captor = ArgumentCaptor.forClass(SysEventOutbox.class);
        verify(outboxMapper).insertJsonb(captor.capture());
        assertEquals("trace-test-1", captor.getValue().getCorrelationId());
    }
}
