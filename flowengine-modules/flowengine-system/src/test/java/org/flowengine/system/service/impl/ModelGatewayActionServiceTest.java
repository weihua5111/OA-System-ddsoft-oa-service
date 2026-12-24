package org.flowengine.system.service.impl;

import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysModelEndpoint;
import org.flowengine.system.domain.SysModelUsage;
import org.flowengine.system.mapper.SysModelEndpointMapper;
import org.flowengine.system.mapper.SysModelUsageMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D1-12-01 模型网关：密钥引用、敏感数据境内路由、失败切换与降级、成本归集。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ModelGatewayActionServiceTest {
    @Mock SysModelEndpointMapper endpointMapper;
    @Mock SysModelUsageMapper usageMapper;

    private ModelGatewayActionService service() { return new ModelGatewayActionService(endpointMapper, usageMapper); }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L); u.setTenantId("000000"); u.setMenuPermission(Set.of(perms));
        return u;
    }

    @Test
    void registerShouldRejectPlaintextKeyAndAcceptSecretRef() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class, () -> service().registerEndpoint(Map.of(
                "code", "m1", "provider", "p", "model", "x", "apiKeyRef", "sk-1234567890abcd", "capabilities", List.of("chat"))));
            assertTrue(ex.getMessage().contains("MODEL_SECRET_REF_ONLY"));
            when(endpointMapper.selectOne(any())).thenReturn(null);
            Map<String, Object> out = service().registerEndpoint(Map.of(
                "code", "m1", "provider", "p", "model", "x", "apiKeyRef", "secret://m1", "capabilities", List.of("chat")));
            assertEquals("m1", out.get("code"));
            assertEquals(true, out.get("apiKeyMasked"));
            verify(endpointMapper).insert(any(SysModelEndpoint.class));
        }
    }

    @Test
    void sensitiveRouteShouldOnlyPickCnEndpointAndFallbackWhenNone() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint us = endpoint(1L, "us-1", "US", 200);
            SysModelEndpoint cn = endpoint(2L, "cn-1", "CN", 100);
            when(endpointMapper.selectList(any())).thenReturn(List.of(us, cn));
            Map<String, Object> route = service().route("chat", true, null);
            assertEquals(Boolean.FALSE, route.get("degraded"));
            assertEquals("cn-1", ((Map<?, ?>) route.get("endpoint")).get("code"));
            assertEquals(List.of("cn-1"), route.get("candidates"));
            when(endpointMapper.selectList(any())).thenReturn(List.of(us));
            Map<String, Object> degraded = service().route("chat", true, null);
            assertEquals(Boolean.TRUE, degraded.get("degraded"));
            assertEquals("local-rules", degraded.get("fallback"));
        }
    }

    @Test
    void invokeShouldFallbackDeterministicallyWhenAllEndpointsFailAndRecordUsage() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint cn = endpoint(2L, "cn-1", "CN", 100);
            cn.setQuotaTokens(100000);
            when(endpointMapper.selectList(any())).thenReturn(List.of(cn));
            when(usageMapper.selectList(any())).thenReturn(List.of());
            Map<String, Object> out = service().invoke(Map.of("capability", "chat", "prompt", "hello", "failCode", "cn-1", "agentCode", "a1"));
            assertEquals(Boolean.TRUE, out.get("degraded"));
            assertEquals("local-fallback", out.get("endpoint"));
            assertEquals(List.of("cn-1:FAILED", "local-fallback:DEGRADED"), out.get("attempts"));
            ArgumentCaptor<SysModelUsage> cap = ArgumentCaptor.forClass(SysModelUsage.class);
            verify(usageMapper, org.mockito.Mockito.times(2)).insert(cap.capture());
            assertEquals("DEGRADED", cap.getAllValues().get(1).getStatus());
            assertEquals("a1", cap.getAllValues().get(1).getAgentCode());
        }
    }

    @Test
    void invokeShouldSkipExhaustedQuotaEndpointAndSucceedOnNext() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint exhausted = endpoint(1L, "cn-1", "CN", 200);
            exhausted.setQuotaTokens(10);
            SysModelEndpoint ok = endpoint(2L, "cn-2", "CN", 100);
            ok.setQuotaTokens(100000);
            when(endpointMapper.selectList(any())).thenReturn(List.of(exhausted, ok));
            when(usageMapper.selectList(any())).thenReturn(List.of(), List.of());
            Map<String, Object> out = service().invoke(Map.of("capability", "chat", "prompt", "hello"));
            assertEquals("cn-2", out.get("endpoint"));
            assertEquals(Boolean.FALSE, out.get("degraded"));
            assertEquals(List.of("cn-1:QUOTA_EXCEEDED", "cn-2:OK"), out.get("attempts"));
        }
    }

    private SysModelEndpoint endpoint(Long id, String code, String region, int priority) {
        SysModelEndpoint e = new SysModelEndpoint();
        e.setEndpointId(id); e.setTenantId("000000"); e.setCode(code); e.setProvider("p"); e.setModel("m");
        e.setCapabilities("[\"chat\"]"); e.setStatus("ACTIVE"); e.setDataRegion(region); e.setPriority(priority);
        e.setApiKeyRef("env://KEY"); e.setQuotaTokens(1000000); e.setCostPer1k(new BigDecimal("0.01"));
        return e;
    }
}
