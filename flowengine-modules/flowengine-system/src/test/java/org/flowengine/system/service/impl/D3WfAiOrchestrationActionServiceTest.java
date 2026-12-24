package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.D3WfAiOrchestration;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.D3WfAiOrchestrationMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 流程 AI 节点、自然语言编排与仿真 核心不变量与安全门禁单测。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D3WfAiOrchestrationActionServiceTest {

    @Mock D3WfAiOrchestrationMapper mapper;
    @Mock SysEventOutboxMapper outboxMapper;
    @Mock D3ConfirmationStore confirmations;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final D3SecuritySupport security = new D3SecuritySupport("test-signing-secret-key-0123456789");

    private D3WfAiOrchestrationActionService service() {
        return new D3WfAiOrchestrationActionService(mapper,
                new D3ActionSupport(outboxMapper, objectMapper), security, confirmations);
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(new java.util.HashSet<>(java.util.Arrays.asList(perms)));
        return u;
    }

    private D3WfAiOrchestration row(String status, String origin, String payload, String snapshot) {
        D3WfAiOrchestration r = new D3WfAiOrchestration();
        r.setId(10L);
        r.setTenantId("000000");
        r.setBizKey("wf-ai-leave");
        r.setStatus(status);
        r.setOrigin(origin);
        r.setPayloadJson(payload);
        r.setSnapshotJson(snapshot);
        r.setVersion(1);
        return r;
    }

    private void auth(MockedStatic<LoginHelper> login, MockedStatic<TenantHelper> tenant, String... perms) {
        login.when(LoginHelper::getLoginUser).thenReturn(user(perms));
        login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(1L);
        tenant.when(TenantHelper::getTenantId).thenReturn("000000");
    }

    @Test void shouldRejectVersionConflictOnConcurrentUpdate() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "ai:workflow:list", "ai:workflow:add", "ai:workflow:publish");
            when(mapper.selectById(10L)).thenReturn(row("DRAFT", "AI_DRAFT", "{}", "{}"));
            when(mapper.update(any(), any())).thenReturn(0);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().act(10L, "simulate", "{}"));
            assertTrue(ex.getMessage().contains("D3_VERSION_CONFLICT"));
        }
    }


    @Test void shouldRejectHighRiskActionWithoutConfirmToken() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "ai:workflow:list", "ai:workflow:add", "ai:workflow:publish");
            when(mapper.selectById(10L)).thenReturn(row("DRAFT", "AI_DRAFT", "{}", "{}"));
            org.mockito.Mockito.doThrow(new ServiceException("[D3_CONFIRM_REQUIRED] 高风险操作需人工确认令牌"))
                    .when(confirmations).consume(any(), any(), any(), any(), any(), any(), any());
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().act(10L, "publish", "{}"));
            assertTrue(ex.getMessage().contains("D3_CONFIRM_REQUIRED"));
            verify(mapper, never()).update(any(), any());
        }
    }


@Test void shouldSaveAndBeIdempotent() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "ai:workflow:add", "ai:workflow:list", "ai:workflow:publish");
            when(mapper.selectOne(any())).thenReturn(null, row("DRAFT", "HUMAN", "{\"nodes\":[\"start\",\"end\"]}", "{}"));
            Map<String, Object> first = service().save("BIZ-1", "{\"nodes\":[\"start\",\"end\"]}", "req-1", false);
            assertEquals("BIZ-1", first.get("bizKey"));
            assertEquals(false, first.get("idempotent"));
            verify(mapper, times(1)).insert(any(D3WfAiOrchestration.class));
            verify(outboxMapper).insertJsonb(any(SysEventOutbox.class));
            assertEquals(true, service().save("BIZ-1", "{\"nodes\":[\"start\",\"end\"]}", "req-1", false).get("idempotent"));
            verify(mapper, times(1)).insert(any(D3WfAiOrchestration.class));
        }
    }

@Test void shouldRejectWithoutPermission() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "workflow:task:query");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().save("BIZ-1", "{}", "req-x", false));
            assertTrue(ex.getMessage().contains("D3_FORBIDDEN"));
            verify(mapper, never()).insert(any(D3WfAiOrchestration.class));
        }
    }

@Test void shouldRejectCrossTenant() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "ai:workflow:add", "ai:workflow:list", "ai:workflow:publish");
            when(mapper.selectById(10L)).thenReturn(row("DRAFT", "HUMAN", "{}", "{}"));
            tenant.when(TenantHelper::getTenantId).thenReturn("000001");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().act(10L, "act", "{}"));
            assertTrue(ex.getMessage().contains("D3_NOT_FOUND"));
            verify(mapper, never()).update(any(), any());
        }
    }

@Test void shouldRejectDraftWithoutNodes() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "ai:workflow:add", "ai:workflow:list", "ai:workflow:publish");
            ServiceException ex = assertThrows(ServiceException.class, () -> service().save("BIZ-1", "{}", "req-x", true));
            assertTrue(ex.getMessage().contains("D3_WF_AI_NODES_REQUIRED"));
            verify(mapper, never()).insert(any(D3WfAiOrchestration.class));
        }
    }

@Test void shouldForbidAiPublish() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "ai:workflow:add", "ai:workflow:list", "ai:workflow:publish");
            when(mapper.selectById(10L)).thenReturn(row("DRAFT", "AI_DRAFT", "{}", "{}"));
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().act(10L, "publish", "{}"));
            assertTrue(ex.getMessage().contains("D3_AI_PUBLISH_FORBIDDEN"));
            verify(mapper, never()).update(any(), any());
        }
    }

@Test void shouldSimulateDraft() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "ai:workflow:add", "ai:workflow:list", "ai:workflow:publish");
            when(mapper.selectById(10L)).thenReturn(row("DRAFT", "AI_DRAFT", "{}", "{}"));
            when(mapper.update(any(), any())).thenReturn(1);
            Map<String, Object> out = service().act(10L, "simulate", "{}");
            assertEquals("SIMULATED", out.get("status"));
            assertEquals(true, out.get("simulated"));
        }
    }

@Test void shouldPublishAfterConfirm() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "ai:workflow:add", "ai:workflow:list", "ai:workflow:publish");
            when(mapper.selectById(10L)).thenReturn(row("SIMULATED", "HUMAN", "{}", "{}"));
            when(mapper.update(any(), any())).thenReturn(1);
            doNothing().when(confirmations).consume(any(), any(), any(), any(), any(), any(), any());
            Map<String, Object> out = service().act(10L, "publish", "{}");
            assertEquals("ACTIVE", out.get("status"));
        }
    }
}
