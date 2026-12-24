package org.flowengine.web.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.domain.event.AiEventOutbox;
import org.flowengine.domain.event.AiEventOutbox.OutboxMessage;
import org.flowengine.system.domain.bo.SysTenantBo;
import org.flowengine.system.domain.vo.SysTenantVo;
import org.flowengine.system.service.ISysTenantPackageService;
import org.flowengine.system.service.ISysTenantService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("dev")
@ExtendWith(MockitoExtension.class)
class TenantGovernanceActionServiceTest {

    @Mock ISysTenantService tenantService;
    @Mock ISysTenantPackageService packageService;
    @Mock TenantQuotaStore quotaStore;
    @Mock ObjectProvider<AiEventOutbox> outboxProvider;
    @Mock AiEventOutbox outbox;

    private MockedStatic<LoginHelper> loginHelper;
    private MockedStatic<TenantHelper> tenantHelper;
    private TenantGovernanceActionService service;

    @BeforeEach
    void setUp() {
        loginHelper = Mockito.mockStatic(LoginHelper.class);
        tenantHelper = Mockito.mockStatic(TenantHelper.class);
        Mockito.lenient().when(outboxProvider.getIfAvailable()).thenReturn(outbox);
        service = new TenantGovernanceActionService(tenantService, packageService, quotaStore, outboxProvider);
    }

    @AfterEach
    void tearDown() {
        loginHelper.close();
        tenantHelper.close();
    }

    private void asSuperAdmin() {
        loginHelper.when(LoginHelper::getUserId).thenReturn(1L);
        loginHelper.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(true);
        tenantHelper.when(TenantHelper::getTenantIdOrDefault).thenReturn("000000");
    }

    private SysTenantVo tenant(String tenantId, String status) {
        SysTenantVo vo = new SysTenantVo();
        vo.setId(9L);
        vo.setTenantId(tenantId);
        vo.setCompanyName("测试企业");
        vo.setStatus(status);
        vo.setPackageId(5L);
        vo.setAccountCount(10L);
        return vo;
    }

    private Map<String, Object> defaults() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("maxUsers", -1L);
        m.put("maxStorageMb", -1L);
        m.put("monthlyAiTokens", -1L);
        m.put("rateLimitPerMinute", 600);
        m.put("persisted", false);
        return m;
    }

    @Test
    void updateQuota_persistsAndEmitsAuditEvent() {
        asSuperAdmin();
        when(tenantService.queryByTenantId("100001")).thenReturn(tenant("100001", "0"));
        when(quotaStore.loadOrDefault("100001")).thenReturn(defaults());

        Map<String, Object> out = service.updateQuota("100001", 20L, 1024L, 100000L, 600);

        assertEquals(true, out.get("success"));
        verify(quotaStore).upsert("100001", 20L, 1024L, 100000L, 600, 1L);
        ArgumentCaptor<OutboxMessage> cap = ArgumentCaptor.forClass(OutboxMessage.class);
        verify(outbox).append(cap.capture());
        OutboxMessage msg = cap.getValue();
        assertEquals("TenantQuotaUpdated", msg.eventType());
        assertEquals("TenantQuota", msg.aggregateType());
        assertEquals("100001", msg.tenantId());
        assertEquals("tenant:100001", msg.partitionKey());
        assertTrue(msg.payloadJson().contains("\"maxUsers\":20"));
    }

    @Test
    void nonSuperAdmin_isDeniedBeforeAnyReadOrWrite() {
        loginHelper.when(LoginHelper::getUserId).thenReturn(2L);
        loginHelper.when(() -> LoginHelper.isSuperAdmin(2L)).thenReturn(false);

        ServiceException quota = assertThrows(ServiceException.class,
                () -> service.updateQuota("100001", 20L, -1L, -1L, 600));
        ServiceException sw = assertThrows(ServiceException.class, () -> service.switchTenant("000000"));

        assertTrue(quota.getMessage().contains("TENANT_FORBIDDEN"));
        assertTrue(sw.getMessage().contains("TENANT_FORBIDDEN"));
        verify(tenantService, never()).queryByTenantId(any());
        verify(quotaStore, never()).upsert(any(), anyLong(), anyLong(), anyLong(), anyInt(), any());
    }

    @Test
    void switchTenant_rejectsDisabledAndAcceptsActive() {
        asSuperAdmin();
        when(tenantService.queryByTenantId("100001")).thenReturn(tenant("100001", "1"));
        ServiceException disabled = assertThrows(ServiceException.class, () -> service.switchTenant("100001"));
        assertTrue(disabled.getMessage().contains("TENANT_DISABLED"));
        tenantHelper.verify(() -> TenantHelper.setDynamic("100001", true), never());

        when(tenantService.queryByTenantId("100001")).thenReturn(tenant("100001", "0"));
        when(tenantService.checkExpireTime("100001")).thenReturn(true);
        Map<String, Object> out = service.switchTenant("100001");
        assertEquals("100001", out.get("activeTenantId"));
        tenantHelper.verify(() -> TenantHelper.setDynamic("100001", true));
    }

    @Test
    void getQuota_unknownTenantFailsClosed_crossTenantRowsZero() {
        asSuperAdmin();
        when(tenantService.queryByTenantId("999999")).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> service.getQuota("999999"));
        assertTrue(ex.getMessage().contains("TENANT_NOT_FOUND"));
        verify(quotaStore, never()).loadOrDefault(any());
        verify(quotaStore, never()).countActiveUsers(any());
    }

    @Test
    void changeTenantStatus_defaultTenantProtectedAndNoOutbox() {
        asSuperAdmin();
        when(tenantService.queryByTenantId("000000")).thenReturn(tenant("000000", "0"));
        Mockito.doThrow(new ServiceException("不允许操作管理租户"))
                .when(tenantService).checkTenantAllowed("000000");
        SysTenantBo bo = new SysTenantBo();
        bo.setTenantId("000000");
        bo.setStatus("1");
        assertThrows(ServiceException.class, () -> service.changeTenantStatus(bo));
        verify(tenantService, never()).updateTenantStatus(any());
        verify(outbox, never()).append(any());
    }

    @Test
    void updateQuota_negativeBelowMinusOneRejected() {
        asSuperAdmin();
        when(tenantService.queryByTenantId("100001")).thenReturn(tenant("100001", "0"));
        when(quotaStore.loadOrDefault("100001")).thenReturn(defaults());
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.updateQuota("100001", -2L, -1L, -1L, 600));
        assertTrue(ex.getMessage().contains("TENANT_QUOTA_INVALID"));
        verify(quotaStore, never()).upsert(any(), anyLong(), anyLong(), anyLong(), anyInt(), any());
    }

    @Test
    void updateTenant_canonicalTenantIdAndSyncQuota() {
        asSuperAdmin();
        when(tenantService.queryById(9L)).thenReturn(tenant("100001", "0"));
        when(tenantService.checkCompanyNameUnique(any())).thenReturn(true);
        when(tenantService.updateByBo(any())).thenReturn(true);
        when(quotaStore.loadOrDefault("100001")).thenReturn(defaults());
        SysTenantBo bo = new SysTenantBo();
        bo.setId(9L);
        bo.setCompanyName("测试企业");
        bo.setAccountCount(15L);

        service.updateTenant(bo);

        assertEquals("100001", bo.getTenantId());
        verify(quotaStore).upsert(eq("100001"), eq(15L), eq(-1L), eq(-1L), eq(600), eq(1L));
        verify(outbox).append(any(OutboxMessage.class));
    }
}