package org.flowengine.system.service.impl;

import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.service.ActionGatewayActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D1-12-03 旧 AI 功能兼容映射与统一内核路由。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class AiCompatActionServiceTest {
    private AiCompatActionService service() { return new AiCompatActionService(); }

    @Test
    void featuresRegressionAndRouteShouldMapToKernelBoundaries() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            LoginUser u = new LoginUser(); u.setUserId(1L); u.setTenantId("000000"); u.setMenuPermission(Set.of("system:config:list"));
            login.when(LoginHelper::getLoginUser).thenReturn(u);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            List<Map<String, Object>> features = service().features();
            assertEquals(14, features.size());
            assertTrue(features.stream().anyMatch(f -> "agent".equals(f.get("feature")) && "/agent-os/tasks".equals(f.get("kernelEndpoint"))));
            Map<String, Object> reg = service().regression();
            // 语义（2026-12-25 起）：passed 只表示静态可判定的「内核路由存在 + 权限声明一致」；
            // legacyRouteRetained / dataCompatible / traceable 未实测，一律 UNKNOWN，
            // 整体 parity 恒为 false，不得被当作「已全量回归通过」。
            assertEquals(14, reg.get("total"));
            assertEquals(Boolean.FALSE, reg.get("parity"));
            assertEquals("UNKNOWN", reg.get("parityStatus"));
            int passed = ((Number) reg.get("passed")).intValue();
            int unknown = ((Number) reg.get("unknown")).intValue();
            assertEquals(14, passed + unknown);
            assertTrue(passed <= 14, "passed 不得超过 total");
            assertTrue(reg.get("verificationStatus") instanceof String);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> items = (List<Map<String, Object>>) reg.get("features");
            assertEquals(14, items.size());
            for (Map<String, Object> item : items) {
                assertEquals("UNKNOWN", item.get("legacyRouteRetainedStatus"));
                assertEquals("UNKNOWN", item.get("dataCompatibleStatus"));
                assertEquals("UNKNOWN", item.get("traceableStatus"));
                assertEquals(Boolean.FALSE, item.get("fullyVerified"));
                assertNotNull(item.get("reason"), "未判定项必须给出原因");
            }
            // 反射核对：ops 已修正为真实内核路由 /monitor/ops/diagnose（原 /ops/governance 无映射），全部特性内核路由可核对
            assertTrue(items.stream().noneMatch(i -> Boolean.FALSE.equals(i.get("kernelAvailable"))),
                "修正后 14 个特性内核路由均应可从真实 Controller 反射核对到");
            Map<String, Object> ops = items.stream().filter(i -> "ops".equals(i.get("feature"))).findFirst().orElseThrow();
            assertEquals("/monitor/ops/diagnose", ops.get("kernelEndpoint"));
            assertEquals(Boolean.TRUE, ops.get("kernelAvailable"));
            assertEquals(Boolean.TRUE, ops.get("permissionConsistent"));
            Map<String, Object> route = service().routeLegacy("knowledge", "corr-1");
            assertEquals("kernel", route.get("delegate"));
            assertEquals("/knowledge/docs", route.get("kernelEndpoint"));
            assertEquals("corr-1", route.get("correlationId"));
            // 不得声称页面完好；无网关上下文时如实 NOT_EXECUTED
            assertEquals(Boolean.FALSE, route.get("legacyPageIntact"));
            assertEquals("UNKNOWN", route.get("legacyPageIntactStatus"));
            assertEquals(Boolean.FALSE, route.get("delegated"));
            assertEquals("NOT_EXECUTED", route.get("delegateStatus"));
            // 存量路由一律反射解析，不得再用手写前缀冒充
            assertNotNull(route.get("legacyRouteSource"));
            assertTrue(String.valueOf(route.get("legacyRouteSource")).startsWith("reflection:")
                || String.valueOf(route.get("legacyRouteSource")).startsWith("unresolved:"),
                "存量路由来源必须标明反射解析或未解析");
            assertTrue(assertThrows(ServiceException.class, () -> service().routeLegacy("unknown", null)).getMessage().contains("AI_COMPAT_FEATURE_UNKNOWN"));
        }
    }

    /**
     * 回归：本类自身不写库，不得再包一层事务。
     * 外层 @Transactional + routeLegacy 内层 catch 会让内核拒绝时的 UnexpectedRollbackException
     * 冒到 HTTP 500（2026-12-25 实测 prompt/skill/eval 三项），把「内核如实拒绝」变成服务端错误。
     */
    @Test
    void serviceMustNotWrapKernelDelegationInOuterTransaction() {
        assertNull(org.springframework.core.annotation.AnnotatedElementUtils
            .findMergedAnnotation(AiCompatActionService.class, org.springframework.transaction.annotation.Transactional.class),
            "AiCompatActionService 不得声明类级事务：委派的事务边界属于网关与内核");
        for (java.lang.reflect.Method m : AiCompatActionService.class.getDeclaredMethods()) {
            assertNull(org.springframework.core.annotation.AnnotatedElementUtils
                .findMergedAnnotation(m, org.springframework.transaction.annotation.Transactional.class),
                "AiCompatActionService 方法不得声明事务: " + m.getName());
        }
    }

    @Test
    void featuresMustExposeResolvedLegacyRoutesInsteadOfHandwrittenPrefixes() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            LoginUser u = new LoginUser(); u.setUserId(1L); u.setTenantId("000000"); u.setMenuPermission(Set.of("system:config:list"));
            login.when(LoginHelper::getLoginUser).thenReturn(u);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            for (Map<String, Object> f : service().features()) {
                assertNotNull(f.get("legacyControllerClass"));
                assertNotNull(f.get("legacyRoutes"));
                assertNotNull(f.get("legacyBackendRoutePresent"));
                assertNotNull(f.get("legacyRouteDeclaredMatchesResolved"));
            }
        }
    }

    private LoginUser adminUser() {
        LoginUser u = new LoginUser(); u.setUserId(1L); u.setTenantId("000000");
        u.setMenuPermission(Set.of("system:config:list"));
        return u;
    }

    /** 具备配置写权限的用户：真实执行（payload.execute=true）必须由该权限兜底。 */
    private LoginUser writerUser() {
        LoginUser u = new LoginUser(); u.setUserId(2L); u.setTenantId("000000");
        u.setMenuPermission(Set.of("system:config:list", "system:config:edit"));
        return u;
    }

    @Test
    void routeLegacyShouldRejectExecuteForReadOnlyUser() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(adminUser());
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ActionGatewayActionPort gateway = mock(ActionGatewayActionPort.class);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("execute", true);
            ServiceException ex = assertThrows(ServiceException.class,
                () -> new AiCompatActionService(gateway).routeLegacy("knowledge", "corr-ro", payload));
            assertTrue(String.valueOf(ex.getMessage()).contains("AI_COMPAT_FORBIDDEN"));
            // 只读用户不得触发任何网关调用
            verify(gateway, org.mockito.Mockito.never())
                .invoke(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.isNull(),
                    org.mockito.ArgumentMatchers.anyMap(), org.mockito.ArgumentMatchers.anyString(),
                    org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyBoolean(),
                    org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.anyBoolean());
        }
    }

    @Test
    void routeLegacyShouldDelegateViaActionGatewayDryRunByDefault() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(adminUser());
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ActionGatewayActionPort gateway = mock(ActionGatewayActionPort.class);
            when(gateway.invoke(eq("knowledge.search"), isNull(), anyMap(), eq("corr-2"), eq("ai-compat"),
                eq(false), isNull(), eq(true)))
                .thenReturn(Map.of("status", "DRY_RUN", "sideEffects", false, "idempotencyRecorded", false));
            Map<String, Object> route = new AiCompatActionService(gateway).routeLegacy("knowledge", "corr-2");
            assertEquals(Boolean.FALSE, route.get("delegated"));
            assertEquals("DRY_RUN", route.get("delegateStatus"));
            assertEquals("DRY_RUN", route.get("delegateGatewayStatus"));
            assertEquals(Boolean.TRUE, route.get("delegateDryRun"));
            assertEquals(Boolean.FALSE, route.get("executeRequested"));
            assertEquals("/knowledge/docs", route.get("kernelEndpoint"));
            assertEquals(Boolean.FALSE, route.get("legacyPageIntact"));
            ArgumentCaptor<Map> argsCap = ArgumentCaptor.forClass(Map.class);
            verify(gateway).invoke(eq("knowledge.search"), isNull(), argsCap.capture(), eq("corr-2"),
                eq("ai-compat"), eq(false), isNull(), eq(true));
            assertEquals("knowledge", argsCap.getValue().get("feature"));
            assertEquals("corr-2", argsCap.getValue().get("correlationId"));
        }
    }

    @Test
    void routeLegacyShouldExecuteOnlyWhenPayloadExecuteTrue() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(writerUser());
            login.when(() -> LoginHelper.isSuperAdmin(2L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ActionGatewayActionPort gateway = mock(ActionGatewayActionPort.class);
            when(gateway.invoke(eq("knowledge.search"), isNull(), anyMap(), eq("corr-3"), eq("ai-compat"),
                eq(false), isNull(), eq(false)))
                .thenReturn(Map.of("status", "SUCCESS", "invocationId", 11L));
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("execute", true);
            payload.put("args", Map.of("query", "报销制度"));
            Map<String, Object> route = new AiCompatActionService(gateway)
                .routeLegacy("knowledge", "corr-3", payload);
            assertEquals(Boolean.TRUE, route.get("executeRequested"));
            assertEquals(Boolean.FALSE, route.get("delegateDryRun"));
            assertEquals(Boolean.TRUE, route.get("delegated"));
            assertEquals("EXECUTED", route.get("delegateStatus"));
            ArgumentCaptor<Map> argsCap = ArgumentCaptor.forClass(Map.class);
            verify(gateway).invoke(eq("knowledge.search"), isNull(), argsCap.capture(), eq("corr-3"),
                eq("ai-compat"), eq(false), isNull(), eq(false));
            assertEquals("报销制度", argsCap.getValue().get("query"));
        }
    }

    @Test
    void routeLegacyShouldReturnGatewayRejectCodeAndNeverSilentSuccess() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(adminUser());
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ActionGatewayActionPort gateway = mock(ActionGatewayActionPort.class);
            when(gateway.invoke(eq("knowledge.search"), isNull(), anyMap(), eq("corr-4"), eq("ai-compat"),
                eq(false), isNull(), eq(true)))
                .thenReturn(Map.of("status", "FAILED", "code", "ACTION_UNKNOWN",
                    "message", "未注册 Action: knowledge.search"));
            Map<String, Object> route = new AiCompatActionService(gateway).routeLegacy("knowledge", "corr-4");
            assertEquals(Boolean.FALSE, route.get("delegated"));
            assertEquals("REJECTED", route.get("delegateStatus"));
            assertEquals("ACTION_UNKNOWN", route.get("delegateRejectCode"));
            assertTrue(String.valueOf(route.get("delegateRejectMessage")).contains("knowledge.search"));

            ActionGatewayActionPort throwing = mock(ActionGatewayActionPort.class);
            when(throwing.invoke(eq("knowledge.search"), isNull(), anyMap(), eq("corr-5"), eq("ai-compat"),
                eq(false), isNull(), eq(true)))
                .thenThrow(new ServiceException("[ACTION_POLICY_UNAVAILABLE] Policy Kernel 未装配"));
            Map<String, Object> rejected = new AiCompatActionService(throwing).routeLegacy("knowledge", "corr-5");
            assertEquals(Boolean.FALSE, rejected.get("delegated"));
            assertEquals("REJECTED", rejected.get("delegateStatus"));
            assertEquals("ACTION_POLICY_UNAVAILABLE", rejected.get("delegateRejectCode"));
        }
    }
}
