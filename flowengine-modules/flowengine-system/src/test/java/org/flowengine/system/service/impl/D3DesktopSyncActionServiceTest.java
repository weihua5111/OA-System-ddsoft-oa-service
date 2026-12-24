package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.D3DesktopSync;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.D3DesktopSyncMapper;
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

/** 桌面端与 Web 核心一致 核心不变量与安全门禁单测。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D3DesktopSyncActionServiceTest {

    @Mock D3DesktopSyncMapper mapper;
    @Mock SysEventOutboxMapper outboxMapper;
    @Mock D3ConfirmationStore confirmations;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final D3SecuritySupport security = new D3SecuritySupport("test-signing-secret-key-0123456789");

    private D3DesktopSyncActionService service() {
        return new D3DesktopSyncActionService(mapper,
                new D3ActionSupport(outboxMapper, objectMapper), security, confirmations);
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(new java.util.HashSet<>(java.util.Arrays.asList(perms)));
        return u;
    }

    private D3DesktopSync row(String status, String origin, String payload, String snapshot) {
        D3DesktopSync r = new D3DesktopSync();
        r.setId(10L);
        r.setTenantId("000000");
        r.setBizKey("desktop-1");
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
            auth(login, tenant, "system:desktop:query", "system:desktop:edit", "system:desktop:list");
            when(mapper.selectById(10L)).thenReturn(row("ACTIVE", "HUMAN", "{}", "{}"));
            when(mapper.update(any(), any())).thenReturn(0);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().act(10L, "degrade", "{}"));
            assertTrue(ex.getMessage().contains("D3_VERSION_CONFLICT"));
        }
    }



@Test void shouldSaveAndBeIdempotent() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "system:desktop:query", "system:desktop:edit", "system:desktop:list");
            when(mapper.selectOne(any())).thenReturn(null, row("DRAFT", "HUMAN", "{\"stateDigest\":\"v1\"}", "{}"));
            Map<String, Object> first = service().save("BIZ-1", "{\"stateDigest\":\"v1\"}", "req-1", false);
            assertEquals("BIZ-1", first.get("bizKey"));
            assertEquals(false, first.get("idempotent"));
            verify(mapper, times(1)).insert(any(D3DesktopSync.class));
            verify(outboxMapper).insertJsonb(any(SysEventOutbox.class));
            assertEquals(true, service().save("BIZ-1", "{\"stateDigest\":\"v1\"}", "req-1", false).get("idempotent"));
            verify(mapper, times(1)).insert(any(D3DesktopSync.class));
        }
    }

@Test void shouldRejectWithoutPermission() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "workflow:task:query");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().save("BIZ-1", "{}", "req-x", false));
            assertTrue(ex.getMessage().contains("D3_FORBIDDEN"));
            verify(mapper, never()).insert(any(D3DesktopSync.class));
        }
    }

@Test void shouldRejectCrossTenant() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "system:desktop:query", "system:desktop:edit", "system:desktop:list");
            when(mapper.selectById(10L)).thenReturn(row("DRAFT", "HUMAN", "{}", "{}"));
            tenant.when(TenantHelper::getTenantId).thenReturn("000001");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().act(10L, "act", "{}"));
            assertTrue(ex.getMessage().contains("D3_NOT_FOUND"));
            verify(mapper, never()).update(any(), any());
        }
    }

@Test void shouldBlockPlaintextCredential() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "system:desktop:query", "system:desktop:edit", "system:desktop:list");
            ServiceException ex = assertThrows(ServiceException.class, () -> service().save("desktop-1", "{\"token\":\"secret\"}", "req-x", false));
            assertTrue(ex.getMessage().contains("D3_DESKTOP_CREDENTIAL_FORBIDDEN"));
            verify(mapper, never()).insert(any(D3DesktopSync.class));
        }
    }

@Test void shouldDegradeWithoutLosingState() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "system:desktop:query", "system:desktop:edit", "system:desktop:list");
            when(mapper.selectById(10L)).thenReturn(row("ACTIVE", "HUMAN", "{}", "{}"));
            when(mapper.update(any(), any())).thenReturn(1);
            Map<String, Object> out = service().act(10L, "degrade", "{}");
            assertEquals("DEGRADED", out.get("status"));
        }
    }
}
