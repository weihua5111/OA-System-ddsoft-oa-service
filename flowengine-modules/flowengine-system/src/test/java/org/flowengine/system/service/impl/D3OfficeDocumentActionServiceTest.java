package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.D3OfficeDocument;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.D3OfficeDocumentMapper;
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

/** OA Office/OnlyOffice 文档/表格/演示/版本 核心不变量与安全门禁单测。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D3OfficeDocumentActionServiceTest {

    @Mock D3OfficeDocumentMapper mapper;
    @Mock SysEventOutboxMapper outboxMapper;
    @Mock D3ConfirmationStore confirmations;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final D3SecuritySupport security = new D3SecuritySupport("test-signing-secret-key-0123456789");

    private D3OfficeDocumentActionService service() {
        return new D3OfficeDocumentActionService(mapper,
                new D3ActionSupport(outboxMapper, objectMapper), security, confirmations);
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(new java.util.HashSet<>(java.util.Arrays.asList(perms)));
        return u;
    }

    private D3OfficeDocument row(String status, String origin, String payload, String snapshot) {
        D3OfficeDocument r = new D3OfficeDocument();
        r.setId(10L);
        r.setTenantId("000000");
        r.setBizKey("doc-1");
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
            auth(login, tenant, "workbench:file:list", "workbench:file:save", "oa:formTemplate:publish");
            when(mapper.selectById(10L)).thenReturn(row("ACTIVE", "HUMAN", "{}", "{}"));
            when(mapper.update(any(), any())).thenReturn(0);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().act(10L, "callback", callbackPayload()));
            assertTrue(ex.getMessage().contains("D3_VERSION_CONFLICT"));
        }
    }



    private String callbackPayload() {
        long ts = System.currentTimeMillis() / 1000;
        String sign = security.sign(security.callbackCanonical("000000", "doc-1", "10", "1", ts, "n-ok"));
        return "{\"sign\":\"" + sign + "\",\"timestamp\":" + ts + ",\"nonce\":\"n-ok\"}";
    }

@Test void shouldSaveAndBeIdempotent() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "workbench:file:list", "workbench:file:save", "oa:formTemplate:publish");
            when(mapper.selectOne(any())).thenReturn(null, row("DRAFT", "HUMAN", "{\"docType\":\"DOC\"}", "{}"));
            Map<String, Object> first = service().save("BIZ-1", "{\"docType\":\"DOC\"}", "req-1", false);
            assertEquals("BIZ-1", first.get("bizKey"));
            assertEquals(false, first.get("idempotent"));
            verify(mapper, times(1)).insert(any(D3OfficeDocument.class));
            verify(outboxMapper).insertJsonb(any(SysEventOutbox.class));
            assertEquals(true, service().save("BIZ-1", "{\"docType\":\"DOC\"}", "req-1", false).get("idempotent"));
            verify(mapper, times(1)).insert(any(D3OfficeDocument.class));
        }
    }

@Test void shouldRejectWithoutPermission() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "workflow:task:query");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().save("BIZ-1", "{}", "req-x", false));
            assertTrue(ex.getMessage().contains("D3_FORBIDDEN"));
            verify(mapper, never()).insert(any(D3OfficeDocument.class));
        }
    }

@Test void shouldRejectCrossTenant() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "workbench:file:list", "workbench:file:save", "oa:formTemplate:publish");
            when(mapper.selectById(10L)).thenReturn(row("DRAFT", "HUMAN", "{}", "{}"));
            tenant.when(TenantHelper::getTenantId).thenReturn("000001");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().act(10L, "act", "{}"));
            assertTrue(ex.getMessage().contains("D3_NOT_FOUND"));
            verify(mapper, never()).update(any(), any());
        }
    }

@Test void shouldRejectBadCallbackSign() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "workbench:file:list", "workbench:file:save", "oa:formTemplate:publish");
            when(mapper.selectById(10L)).thenReturn(row("ACTIVE", "HUMAN", "{}", "{}"));
            ServiceException ex = assertThrows(ServiceException.class, () -> service().act(10L, "callback", "{\"sign\":\"bad\",\"timestamp\":0,\"nonce\":\"n1\"}"));
            assertTrue(ex.getMessage().contains("D3_OFFICE_SIGN_INVALID"));
            verify(mapper, never()).insert(any(D3OfficeDocument.class));
        }
    }

@Test void shouldAcceptValidCallback() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, "workbench:file:list", "workbench:file:save", "oa:formTemplate:publish");
            when(mapper.selectById(10L)).thenReturn(row("ACTIVE", "HUMAN", "{}", "{}"));
            when(mapper.update(any(), any())).thenReturn(1);
            Map<String, Object> out = service().act(10L, "callback", callbackPayload());
            assertEquals(2, out.get("version"));
        }
    }
}
