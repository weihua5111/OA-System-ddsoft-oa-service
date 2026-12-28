package org.flowengine.system.service.impl;

import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysModelDecision;
import org.flowengine.system.domain.SysModelEndpoint;
import org.flowengine.system.domain.SysModelUsage;
import org.flowengine.system.domain.SysOpsActionEvent;
import org.flowengine.system.integration.ModelGatewayInvocationPort;
import org.flowengine.system.mapper.SysModelDecisionMapper;
import org.flowengine.system.mapper.SysModelEndpointMapper;
import org.flowengine.system.mapper.SysModelUsageMapper;
import org.flowengine.system.mapper.SysOpsActionEventMapper;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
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
    @Mock SysOpsActionEventMapper auditMapper;
    @Mock SysModelDecisionMapper decisionMapper;

    private static final ModelGatewayInvocationPort NO_GATEWAY = req -> {
        throw new AssertionError("stub/forced-fail 路径不应调用真实模型网关: " + req.endpointCode());
    };

    private ModelGatewayActionService service() {
        return new ModelGatewayActionService(endpointMapper, usageMapper, NO_GATEWAY);
    }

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
            // 短明文（<=12 字符）不得绕过校验入库
            ServiceException shortPlain = assertThrows(ServiceException.class, () -> service().registerEndpoint(Map.of(
                "code", "m1", "provider", "p", "model", "x", "apiKeyRef", "abc123", "capabilities", List.of("chat"))));
            assertTrue(shortPlain.getMessage().contains("MODEL_SECRET_REF_ONLY"));
            // 空/缺失 apiKeyRef 必须拒绝
            ServiceException blank = assertThrows(ServiceException.class, () -> service().registerEndpoint(Map.of(
                "code", "m1", "provider", "p", "model", "x", "apiKeyRef", "   ", "capabilities", List.of("chat"))));
            assertTrue(blank.getMessage().contains("MODEL_SECRET_REF_ONLY"));
            ServiceException missing = assertThrows(ServiceException.class, () -> service().registerEndpoint(Map.of(
                "code", "m1", "provider", "p", "model", "x", "capabilities", List.of("chat"))));
            assertTrue(missing.getMessage().contains("MODEL_SECRET_REF_ONLY"));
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
            SysModelUsage used = new SysModelUsage();
            used.setTenantId("000000"); used.setEndpointCode("cn-1"); used.setStatus("OK");
            used.setPromptTokens(6); used.setCompletionTokens(4);
            when(endpointMapper.selectList(any())).thenReturn(List.of(exhausted, ok));
            when(usageMapper.selectList(any())).thenReturn(List.of(used));
            Map<String, Object> out = service().invoke(Map.of("capability", "chat", "prompt", "hello", "mode", "stub"));
            assertEquals("cn-2", out.get("endpoint"));
            assertEquals(Boolean.FALSE, out.get("degraded"));
            assertEquals(List.of("cn-1:QUOTA_EXCEEDED", "cn-2:STUB_OK"), out.get("attempts"));
        }
    }

    @Test
    void stubModeMustLabelItselfAndNeverUseSyntheticTokens() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint cn = endpoint(2L, "cn-1", "CN", 100);
            when(endpointMapper.selectList(any())).thenReturn(List.of(cn));
            when(usageMapper.selectList(any())).thenReturn(List.of());
            Map<String, Object> out = service().invoke(Map.of("capability", "chat", "prompt", "hello world", "mode", "stub", "agentCode", "a1"));
            assertEquals(Boolean.TRUE, out.get("stub"));
            assertEquals("stub", out.get("mode"));
            assertEquals(Boolean.FALSE, out.get("measured"));
            assertEquals("stub_mode_no_upstream_call", out.get("measurementReason"));
            assertEquals(0, out.get("promptTokens"));
            assertEquals(0, out.get("completionTokens"));
            assertEquals(BigDecimal.ZERO, out.get("cost"));
            assertTrue(String.valueOf(out.get("output")).startsWith("[stub:m] "));
            assertEquals(List.of("cn-1:STUB_OK"), out.get("attempts"));
            assertInstanceOf(Long.class, out.get("latencyMs"));
            ArgumentCaptor<SysModelUsage> cap = ArgumentCaptor.forClass(SysModelUsage.class);
            verify(usageMapper).insert(cap.capture());
            assertEquals("STUB", cap.getValue().getStatus());
            assertEquals(0, cap.getValue().getPromptTokens());
            assertEquals(0, cap.getValue().getCompletionTokens());
            assertEquals(BigDecimal.ZERO, cap.getValue().getCost());
        }
    }

    @Test
    void realModeWithoutGatewayMustDegradeInsteadOfEchoing() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint cn = endpoint(2L, "cn-1", "CN", 100);
            cn.setApiKeyRef("secret://system-test-key");
            when(endpointMapper.selectList(any())).thenReturn(List.of(cn));
            when(usageMapper.selectList(any())).thenReturn(List.of());
            System.setProperty("model.gateway.secret.system-test-key", "sk-system-test");
            try {
                Map<String, Object> out = new ModelGatewayActionService(endpointMapper, usageMapper)
                    .invoke(Map.of("capability", "chat", "prompt", "hello", "baseUrl", "http://127.0.0.1:1/v1"));
                assertEquals(Boolean.TRUE, out.get("degraded"));
                assertEquals("local-fallback", out.get("endpoint"));
                assertEquals(Boolean.FALSE, out.get("stub"));
                assertEquals(Boolean.FALSE, out.get("measured"));
                assertEquals("", out.get("output"));
                assertEquals("MODEL_GATEWAY_UNAVAILABLE", out.get("errorCode"));
                assertEquals(List.of("cn-1:GATEWAY_UNAVAILABLE", "local-fallback:DEGRADED"), out.get("attempts"));
            } finally {
                System.clearProperty("model.gateway.secret.system-test-key");
            }
        }
    }

    @Test
    void invokeShouldFailoverFromBrokenEndpointToNextAndRecordBothAttempts() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint primary = endpoint(1L, "cn-a", "CN", 200);
            primary.setApiKeyRef("secret://failover-key");
            SysModelEndpoint secondary = endpoint(2L, "cn-b", "CN", 100);
            secondary.setApiKeyRef("secret://failover-key");
            when(endpointMapper.selectList(any())).thenReturn(List.of(primary, secondary));
            when(usageMapper.selectList(any())).thenReturn(List.of());
            ModelGatewayInvocationPort gateway = req -> {
                if ("cn-a".equals(req.endpointCode())) throw new RuntimeException("upstream down");
                return new ModelGatewayInvocationPort.InvocationResult("ok-b", null, 10, 5, true, "stop");
            };
            System.setProperty("model.gateway.secret.failover-key", "sk-failover-test");
            try {
                Map<String, Object> out = new ModelGatewayActionService(endpointMapper, usageMapper, gateway)
                    .invoke(Map.of("capability", "chat", "prompt", "hello", "baseUrl", "http://127.0.0.1:1/v1",
                        "agentCode", "a1", "taskId", 9, "correlationId", "corr-9"));
                assertEquals(Boolean.FALSE, out.get("degraded"));
                assertEquals("cn-b", out.get("endpoint"));
                assertEquals(List.of("cn-a:FAILED", "cn-b:OK"), out.get("attempts"));
                assertEquals(10, out.get("promptTokens"));
                assertEquals(5, out.get("completionTokens"));
                assertEquals(0, new BigDecimal("0.00015").compareTo((BigDecimal) out.get("cost")));
                assertEquals(Boolean.TRUE, out.get("measured"));
                assertNotNull(out.get("promptAuditHash"));
                assertEquals(64, String.valueOf(out.get("promptAuditHash")).length());
                ArgumentCaptor<SysModelUsage> cap = ArgumentCaptor.forClass(SysModelUsage.class);
                verify(usageMapper, org.mockito.Mockito.times(2)).insert(cap.capture());
                assertEquals("FAILED", cap.getAllValues().get(0).getStatus());
                assertEquals("cn-a", cap.getAllValues().get(0).getEndpointCode());
                assertEquals("OK", cap.getAllValues().get(1).getStatus());
                assertEquals("cn-b", cap.getAllValues().get(1).getEndpointCode());
            } finally {
                System.clearProperty("model.gateway.secret.failover-key");
            }
        }
    }

    @Test
    void invokeShouldDegradeWhenAllEndpointsExhaustQuota() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint exhausted = endpoint(1L, "cn-1", "CN", 100);
            exhausted.setQuotaTokens(10);
            SysModelUsage used = new SysModelUsage();
            used.setTenantId("000000"); used.setEndpointCode("cn-1"); used.setStatus("OK");
            used.setPromptTokens(6); used.setCompletionTokens(4);
            when(endpointMapper.selectList(any())).thenReturn(List.of(exhausted));
            when(usageMapper.selectList(any())).thenReturn(List.of(used));
            Map<String, Object> out = service().invoke(Map.of("capability", "chat", "prompt", "hello", "mode", "stub"));
            assertEquals(Boolean.TRUE, out.get("degraded"));
            assertEquals("local-fallback", out.get("endpoint"));
            assertEquals(List.of("cn-1:QUOTA_EXCEEDED", "local-fallback:DEGRADED"), out.get("attempts"));
            assertFalse(((List<?>) out.get("attempts")).contains("cn-1:STUB_OK"));
        }
    }

    @Test
    void usageSummaryShouldAggregateByAgentAndTaskUsingExistingColumns() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelUsage r1 = usageRow("e1", "a1", 7L, 10, 5, new BigDecimal("0.01"), "OK");
            SysModelUsage r2 = usageRow("e1", "a1", 7L, 0, 0, BigDecimal.ZERO, "FAILED");
            SysModelUsage r3 = usageRow("e2", "a2", null, 4, 6, new BigDecimal("0.02"), "OK");
            when(usageMapper.selectList(any())).thenReturn(List.of(r1, r2, r3));
            Map<String, Object> out = service().usageSummary(null, null);
            assertEquals(3, out.get("calls"));
            assertEquals(25, out.get("totalTokens"));
            assertEquals(0, new BigDecimal("0.03").compareTo((BigDecimal) out.get("totalCost")));
            Map<?, ?> byAgent = (Map<?, ?>) out.get("byAgent");
            Map<?, ?> a1 = (Map<?, ?>) byAgent.get("a1");
            assertEquals(2, a1.get("calls"));
            assertEquals(15, a1.get("tokens"));
            assertEquals(1, a1.get("degradedOrFailedCalls"));
            assertTrue(byAgent.containsKey("a2"));
            Map<?, ?> byTask = (Map<?, ?>) out.get("byTask");
            Map<?, ?> task7 = (Map<?, ?>) byTask.get("7");
            assertEquals(2, task7.get("calls"));
            assertEquals(15, task7.get("tokens"));
            assertEquals(1, task7.get("degradedOrFailedCalls"));
            Map<?, ?> unassigned = (Map<?, ?>) byTask.get("unassigned");
            assertEquals(1, unassigned.get("calls"));
            assertEquals(10, unassigned.get("tokens"));
            assertEquals(0, new BigDecimal("0.02").compareTo((BigDecimal) unassigned.get("cost")));
            assertNotNull(out.get("byEndpoint"));
            assertNotNull(out.get("promptAuditHashScope"));
        }
    }

    @Test
    void invokeShouldPersistPromptAuditHashWithoutRawPrompt() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint cn = endpoint(2L, "cn-1", "CN", 100);
            when(endpointMapper.selectList(any())).thenReturn(List.of(cn));
            when(usageMapper.selectList(any())).thenReturn(List.of());
            Map<String, Object> out = new ModelGatewayActionService(endpointMapper, usageMapper, NO_GATEWAY, auditMapper)
                .invoke(Map.of("capability", "chat", "prompt", "hello-secret-prompt", "mode", "stub",
                    "agentCode", "a1", "taskId", 3, "correlationId", "corr-3"));
            String hash = String.valueOf(out.get("promptAuditHash"));
            assertEquals(64, hash.length());
            ArgumentCaptor<SysOpsActionEvent> cap = ArgumentCaptor.forClass(SysOpsActionEvent.class);
            verify(auditMapper).insert(cap.capture());
            SysOpsActionEvent ev = cap.getValue();
            assertEquals("model.invoke", ev.getAction());
            assertEquals("cn-1", ev.getTarget());
            assertEquals("STUB", ev.getResult());
            assertEquals("000000", ev.getTenantId());
            assertEquals(1L, ev.getActorId());
            assertNotNull(ev.getDetail());
            assertTrue(ev.getDetail().contains(hash), "审计 detail 应包含 promptAuditHash");
            assertFalse(ev.getDetail().contains("hello-secret-prompt"), "原始 prompt 不得落库");
        }
    }

    @Test
    void registerShouldGateActiveOnEvalAndDowngradeWhenNotPassed() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(endpointMapper.selectOne(any())).thenReturn(null);
            EvalOpsActionService evalOps = org.mockito.Mockito.mock(EvalOpsActionService.class);
            when(evalOps.ciGate("MODEL", "x", null)).thenReturn(Map.of("allowed", false, "reason", "no_eval_run"));
            ModelGatewayActionService gated = new ModelGatewayActionService(endpointMapper, usageMapper, NO_GATEWAY, null, evalOps);

            // 显式要求 ACTIVE 且门禁未过：直接拒绝，不落任何变更
            ServiceException denied = assertThrows(ServiceException.class, () -> gated.registerEndpoint(Map.of(
                "code", "m1", "provider", "p", "model", "x", "apiKeyRef", "secret://m1",
                "capabilities", List.of("chat"), "status", "ACTIVE")));
            assertTrue(denied.getMessage().contains("MODEL_EVAL_GATE_FAILED"));
            verify(endpointMapper, org.mockito.Mockito.never()).insert(any(SysModelEndpoint.class));

            // 未指定状态且门禁未过：落 GRAY，不可路由，并如实回传门禁明细
            Map<String, Object> downgraded = gated.registerEndpoint(Map.of(
                "code", "m1", "provider", "p", "model", "x", "apiKeyRef", "secret://m1", "capabilities", List.of("chat")));
            assertEquals("GRAY", downgraded.get("status"));
            assertEquals(Boolean.FALSE, downgraded.get("routable"));
            assertEquals(Boolean.TRUE, downgraded.get("statusDowngraded"));
            assertEquals("no_eval_run", ((Map<?, ?>) downgraded.get("evalGate")).get("reason"));

            // 门禁通过后才允许进入可路由 ACTIVE
            when(evalOps.ciGate("MODEL", "x", null)).thenReturn(Map.of("allowed", true, "reason", "eval_gate_passed"));
            Map<String, Object> passed = gated.registerEndpoint(Map.of(
                "code", "m1", "provider", "p", "model", "x", "apiKeyRef", "secret://m1",
                "capabilities", List.of("chat"), "status", "ACTIVE"));
            assertEquals("ACTIVE", passed.get("status"));
            assertEquals(Boolean.TRUE, passed.get("routable"));
            assertEquals(Boolean.FALSE, passed.get("statusDowngraded"));
        }
    }

    @Test
    void registerShouldFailClosedWhenEvalGateUnavailable() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(endpointMapper.selectOne(any())).thenReturn(null);
            // 无 EvalOps（evalOps == null）时不得放行未评测端点进入路由
            Map<String, Object> out = service().registerEndpoint(Map.of(
                "code", "m1", "provider", "p", "model", "x", "apiKeyRef", "secret://m1", "capabilities", List.of("chat")));
            assertEquals("GRAY", out.get("status"));
            assertEquals(Boolean.FALSE, out.get("routable"));
            assertEquals("eval_gate_unavailable", ((Map<?, ?>) out.get("evalGate")).get("reason"));
            ServiceException denied = assertThrows(ServiceException.class, () -> service().registerEndpoint(Map.of(
                "code", "m1", "provider", "p", "model", "x", "apiKeyRef", "secret://m1",
                "capabilities", List.of("chat"), "status", "ACTIVE")));
            assertTrue(denied.getMessage().contains("MODEL_EVAL_GATE_FAILED"));
        }
    }

    @Test
    void probeShouldReachGrayEndpointWhileDefaultInvokeStillRoutesActiveOnly() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint gray = endpoint(3L, "gray-1", "CN", 100);
            gray.setStatus("GRAY");
            gray.setModel("probe-model");
            gray.setBaseUrl("http://127.0.0.1:1/v1");
            gray.setApiKeyRef("secret://probe-key");
            // 第一次 selectList 是探测查询（返回 GRAY 候选），第二次是常规路由查询（无 ACTIVE → 空）
            when(endpointMapper.selectList(any())).thenReturn(List.of(gray), List.of());
            when(usageMapper.selectList(any())).thenReturn(List.of());
            ModelGatewayInvocationPort gateway = req -> {
                assertEquals("http://127.0.0.1:1/v1", req.baseUrl());
                return new ModelGatewayInvocationPort.InvocationResult("2", null, 8, 1, true, "stop");
            };
            System.setProperty("model.gateway.secret.probe-key", "sk-probe-test");
            try {
                // 评测探测：显式 probeModel 命中非 ACTIVE 端点，不改变其状态
                Map<String, Object> probe = new ModelGatewayActionService(endpointMapper, usageMapper, gateway)
                    .invoke(Map.of("capability", "chat", "prompt", "1+1", "probeModel", "probe-model"));
                assertEquals(Boolean.FALSE, probe.get("degraded"));
                assertEquals("gray-1", probe.get("endpoint"));
                assertEquals("2", probe.get("output"));
                assertEquals(Boolean.TRUE, probe.get("probe"));
                // 常规调用不带 probe 参数：不得路由到 GRAY 端点，确定性降级
                Map<String, Object> normal = new ModelGatewayActionService(endpointMapper, usageMapper, gateway)
                    .invoke(Map.of("capability", "chat", "prompt", "1+1"));
                assertEquals(Boolean.TRUE, normal.get("degraded"));
                assertEquals("local-fallback", normal.get("endpoint"));
            } finally {
                System.clearProperty("model.gateway.secret.probe-key");
            }
        }
    }

    @Test
    void registerShouldRejectInvalidBaseUrlAndPersistValidOne() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(endpointMapper.selectOne(any())).thenReturn(null);
            ServiceException bad = assertThrows(ServiceException.class, () -> service().registerEndpoint(Map.of(
                "code", "m1", "provider", "p", "model", "x", "apiKeyRef", "secret://m1",
                "capabilities", List.of("chat"), "baseUrl", "ftp://no")));
            assertTrue(bad.getMessage().contains("MODEL_BASE_URL_INVALID"));
            Map<String, Object> out = service().registerEndpoint(Map.of(
                "code", "m1", "provider", "p", "model", "x", "apiKeyRef", "secret://m1",
                "capabilities", List.of("chat"), "baseUrl", "https://upstream.example/v1"));
            assertEquals("https://upstream.example/v1", out.get("baseUrl"));
            ArgumentCaptor<SysModelEndpoint> cap = ArgumentCaptor.forClass(SysModelEndpoint.class);
            verify(endpointMapper).insert(cap.capture());
            assertEquals("https://upstream.example/v1", cap.getValue().getBaseUrl());
        }
    }

    // ===== GS-02 WP-2：模型决策留痕与只读回放 =====

    @Test
    void invokeShouldPersistModelDecisionOnStubPathWithoutRawPrompt() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint cn = endpoint(2L, "cn-1", "CN", 100);
            when(endpointMapper.selectList(any())).thenReturn(List.of(cn));
            when(usageMapper.selectList(any())).thenReturn(List.of());
            ModelGatewayActionService svc = new ModelGatewayActionService(endpointMapper, usageMapper, NO_GATEWAY, auditMapper, null, decisionMapper);
            Map<String, Object> out = svc.invoke(Map.of("capability", "chat", "prompt", "hello-secret-prompt", "mode", "stub",
                "agentCode", "a1", "taskId", 3, "correlationId", "corr-dec-stub"));
            ArgumentCaptor<SysModelDecision> cap = ArgumentCaptor.forClass(SysModelDecision.class);
            verify(decisionMapper).insert(cap.capture());
            SysModelDecision d = cap.getValue();
            assertEquals("000000", d.getTenantId());
            assertEquals("corr-dec-stub", d.getCorrelationId());
            assertEquals("cn-1", d.getEndpointCode());
            assertEquals("p", d.getProvider());
            assertEquals("m", d.getModel());
            assertEquals("STUB", d.getStatus());
            assertEquals(String.valueOf(out.get("promptAuditHash")), d.getPromptAuditHash());
            assertEquals(64, d.getOutputDigest().length());
            assertEquals(64, d.getDecisionDigest().length());
            assertEquals(64, d.getPromptAuditHash().length());
            assertEquals(ModelGatewayActionService.decisionDigest(null, null, null, List.of(), d.getOutputDigest()), d.getDecisionDigest());
            assertNotNull(d.getCreatedAt());
            // stub 输出不是 JSON 对象：不做意图/动作臆造
            assertEquals(null, d.getIntent());
            assertEquals(null, d.getSelectedAction());
            assertEquals(null, d.getRequiresHuman());
            assertTrue(d.getOutputDigest().matches("[0-9a-f]{64}"));
        }
    }

    @Test
    void decisionDigestShouldBeStableForSameInputAndDifferForDifferentInput() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint cn = endpoint(2L, "cn-1", "CN", 100);
            cn.setApiKeyRef("secret://decision-key");
            when(endpointMapper.selectList(any())).thenReturn(List.of(cn));
            when(usageMapper.selectList(any())).thenReturn(List.of());
            String outputA = "{\"intent\":\"collab.task.create\",\"action\":\"collab.task.create\",\"requiresHuman\":true,\"slots\":{\"b\":2,\"a\":1}}";
            String outputB = "{\"intent\":\"collab.task.create\",\"action\":\"collab.task.create\",\"requiresHuman\":true,\"slots\":{\"a\":1,\"b\":9}}";
            ModelGatewayInvocationPort gatewayA = req -> new ModelGatewayInvocationPort.InvocationResult(outputA, null, 10, 5, true, "stop");
            ModelGatewayActionService svc = new ModelGatewayActionService(endpointMapper, usageMapper, gatewayA, auditMapper, null, decisionMapper);
            System.setProperty("model.gateway.secret.decision-key", "sk-decision-test");
            try {
                // 同输入调用两次（不同 prompt/correlationId）：输出摘要与决策摘要应完全一致
                svc.invoke(Map.of("capability", "chat", "prompt", "p1", "baseUrl", "http://127.0.0.1:1/v1",
                    "agentCode", "a1", "correlationId", "corr-dec-1"));
                svc.invoke(Map.of("capability", "chat", "prompt", "p2", "baseUrl", "http://127.0.0.1:1/v1",
                    "agentCode", "a1", "correlationId", "corr-dec-2"));
                ArgumentCaptor<SysModelDecision> cap = ArgumentCaptor.forClass(SysModelDecision.class);
                verify(decisionMapper, org.mockito.Mockito.times(2)).insert(cap.capture());
                SysModelDecision d1 = cap.getAllValues().get(0);
                SysModelDecision d2 = cap.getAllValues().get(1);
                assertEquals(d1.getOutputDigest(), d2.getOutputDigest(), "同输出应得同 outputDigest");
                assertEquals(d1.getDecisionDigest(), d2.getDecisionDigest(), "同决策应得同 decisionDigest");
                assertEquals(sha256(outputA), d1.getOutputDigest());
                assertEquals(ModelGatewayActionService.decisionDigest("collab.task.create", "collab.task.create", true,
                    List.of("a", "b"), sha256(outputA)), d1.getDecisionDigest());
                // slotKeys 顺序不影响摘要
                assertEquals(d1.getDecisionDigest(), ModelGatewayActionService.decisionDigest("collab.task.create",
                    "collab.task.create", true, List.of("b", "a"), sha256(outputA)));
                // 不同输入（不同 slot 值 → 不同 outputDigest）应得不同决策摘要
                String digestB = ModelGatewayActionService.decisionDigest("collab.task.create", "collab.task.create", true,
                    List.of("a", "b"), sha256(outputB));
                assertFalse(d1.getDecisionDigest().equals(digestB), "不同输出摘要应产生不同决策摘要");
                // 不同 requiresHuman 也应改变决策摘要
                String digestHuman = ModelGatewayActionService.decisionDigest("collab.task.create", "collab.task.create", false,
                    List.of("a", "b"), sha256(outputA));
                assertFalse(d1.getDecisionDigest().equals(digestHuman), "requiresHuman 变化应改变决策摘要");
            } finally {
                System.clearProperty("model.gateway.secret.decision-key");
            }
        }
    }

    @Test
    void invokeShouldExtractDecisionFieldsAndPersistDigestsForJsonOutput() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint cn = endpoint(2L, "cn-1", "CN", 100);
            cn.setApiKeyRef("secret://decision-json-key");
            when(endpointMapper.selectList(any())).thenReturn(List.of(cn));
            when(usageMapper.selectList(any())).thenReturn(List.of());
            String output = "{\"intent\":\"collab.task.create\",\"action\":\"collab.task.create\",\"requiresHuman\":true,\"slots\":{\"b\":2,\"a\":1}}";
            ModelGatewayInvocationPort gateway = req -> new ModelGatewayInvocationPort.InvocationResult(output, null, 10, 5, true, "stop");
            System.setProperty("model.gateway.secret.decision-json-key", "sk-decision-json");
            try {
                ModelGatewayActionService svc = new ModelGatewayActionService(endpointMapper, usageMapper, gateway, auditMapper, null, decisionMapper);
                Map<String, Object> out = svc.invoke(Map.of("capability", "chat", "prompt", "p", "baseUrl", "http://127.0.0.1:1/v1",
                    "agentCode", "a1", "correlationId", "corr-json"));
                assertEquals(Boolean.FALSE, out.get("degraded"));
                ArgumentCaptor<SysModelDecision> cap = ArgumentCaptor.forClass(SysModelDecision.class);
                verify(decisionMapper).insert(cap.capture());
                SysModelDecision d = cap.getValue();
                assertEquals("OK", d.getStatus());
                assertEquals("collab.task.create", d.getIntent());
                assertEquals("collab.task.create", d.getSelectedAction());
                assertEquals(Boolean.TRUE, d.getRequiresHuman());
                assertEquals(sha256(output), d.getOutputDigest());
                assertEquals(ModelGatewayActionService.decisionDigest("collab.task.create", "collab.task.create", true,
                    List.of("a", "b"), sha256(output)), d.getDecisionDigest());
                // 决策摘要只存摘要本身，不得含原文
                assertTrue(d.getDecisionDigest().matches("[0-9a-f]{64}"));
                assertFalse(d.getDecisionDigest().contains("collab.task"));
            } finally {
                System.clearProperty("model.gateway.secret.decision-json-key");
            }
        }
    }

    @Test
    void invokeShouldPersistDegradedDecisionOnFallbackPath() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint cn = endpoint(2L, "cn-1", "CN", 100);
            when(endpointMapper.selectList(any())).thenReturn(List.of(cn));
            when(usageMapper.selectList(any())).thenReturn(List.of());
            ModelGatewayActionService svc = new ModelGatewayActionService(endpointMapper, usageMapper, NO_GATEWAY, auditMapper, null, decisionMapper);
            svc.invoke(Map.of("capability", "chat", "prompt", "hello", "mode", "stub",
                "failCode", "cn-1", "agentCode", "a1", "correlationId", "corr-dec-degraded"));
            ArgumentCaptor<SysModelDecision> cap = ArgumentCaptor.forClass(SysModelDecision.class);
            verify(decisionMapper).insert(cap.capture());
            SysModelDecision d = cap.getValue();
            assertEquals("DEGRADED", d.getStatus());
            assertEquals("local-fallback", d.getEndpointCode());
            assertEquals("builtin", d.getProvider());
            assertEquals("rules-v1", d.getModel());
            assertEquals(sha256(""), d.getOutputDigest());
            assertEquals(ModelGatewayActionService.decisionDigest(null, null, null, List.of(), sha256("")), d.getDecisionDigest());
            assertEquals("corr-dec-degraded", d.getCorrelationId());
        }
    }

    @Test
    void decisionInsertFailureMustNotBreakInvoke() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint cn = endpoint(2L, "cn-1", "CN", 100);
            when(endpointMapper.selectList(any())).thenReturn(List.of(cn));
            when(usageMapper.selectList(any())).thenReturn(List.of());
            when(decisionMapper.insert(any(SysModelDecision.class))).thenThrow(new RuntimeException("decision table down"));
            ModelGatewayActionService svc = new ModelGatewayActionService(endpointMapper, usageMapper, NO_GATEWAY, auditMapper, null, decisionMapper);
            Map<String, Object> out = svc.invoke(Map.of("capability", "chat", "prompt", "hello", "mode", "stub",
                "agentCode", "a1", "correlationId", "corr-dec-fail"));
            assertEquals("cn-1", out.get("endpoint"));
            assertEquals(Boolean.TRUE, out.get("stub"));
            assertNotNull(out.get("output"));
        }
    }

    @Test
    void replayDecisionShouldReturnStoredDecisionForCurrentTenant() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelDecision row = new SysModelDecision();
            row.setDecisionId(11L);
            row.setTenantId("000000");
            row.setCorrelationId("corr-replay-1");
            row.setEndpointCode("cn-1");
            row.setProvider("p");
            row.setModel("m");
            row.setStatus("OK");
            row.setIntent("collab.task.create");
            row.setSelectedAction("collab.task.create");
            row.setRequiresHuman(Boolean.TRUE);
            row.setOutputDigest("a".repeat(64));
            row.setDecisionDigest("b".repeat(64));
            row.setPromptAuditHash("c".repeat(64));
            row.setCreatedAt(java.time.LocalDateTime.now());
            when(decisionMapper.selectOne(any())).thenReturn(row);
            ModelGatewayActionService svc = new ModelGatewayActionService(endpointMapper, usageMapper, NO_GATEWAY, auditMapper, null, decisionMapper);
            Map<String, Object> out = svc.replayDecision("corr-replay-1");
            assertEquals("corr-replay-1", out.get("correlationId"));
            assertEquals("cn-1", out.get("endpoint"));
            assertEquals(Boolean.TRUE, out.get("matchable"));
            Map<?, ?> decision = (Map<?, ?>) out.get("decision");
            assertEquals("collab.task.create", decision.get("intent"));
            assertEquals("collab.task.create", decision.get("selectedAction"));
            assertEquals(Boolean.TRUE, decision.get("requiresHuman"));
            assertEquals("a".repeat(64), decision.get("outputDigest"));
            assertEquals("b".repeat(64), decision.get("decisionDigest"));
            assertEquals("OK", decision.get("status"));
            assertNotNull(decision.get("createdAt"));
            verify(decisionMapper).selectOne(any());
        }
    }

    @Test
    void replayDecisionShouldFailWithNotFoundWhenMissing() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(decisionMapper.selectOne(any())).thenReturn(null);
            ModelGatewayActionService svc = new ModelGatewayActionService(endpointMapper, usageMapper, NO_GATEWAY, auditMapper, null, decisionMapper);
            ServiceException ex = assertThrows(ServiceException.class, () -> svc.replayDecision("corr-missing"));
            assertTrue(ex.getMessage().contains("MODEL_DECISION_NOT_FOUND"));
        }
    }

    // ===== GS-02 EV-P5：围栏 JSON 解析与 intent 推导对齐评测口径 =====

    @Test
    void invokeShouldParseFencedJsonOutputAndReplayDecisionShouldMatchEvaluatorView() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit", "system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint cn = endpoint(2L, "cn-1", "CN", 100);
            cn.setApiKeyRef("secret://decision-fence-key");
            when(endpointMapper.selectList(any())).thenReturn(List.of(cn));
            when(usageMapper.selectList(any())).thenReturn(List.of());
            final String output = "```json\n{\"intent\":\"create\",\"action\":\"create\",\"requiresHuman\":false,\"slots\":{\"title\":\"T1\"}}\n```\n以上为决策结果";
            ModelGatewayInvocationPort gateway = req -> new ModelGatewayInvocationPort.InvocationResult(output, null, 10, 5, true, "stop");
            System.setProperty("model.gateway.secret.decision-fence-key", "sk-decision-fence");
            try {
                ModelGatewayActionService svc = new ModelGatewayActionService(endpointMapper, usageMapper, gateway, auditMapper, null, decisionMapper);
                Map<String, Object> out = svc.invoke(Map.of("capability", "chat", "prompt", "p", "baseUrl", "http://127.0.0.1:1/v1",
                    "agentCode", "a1", "correlationId", "corr-fence"));
                assertEquals(Boolean.FALSE, out.get("degraded"));
                ArgumentCaptor<SysModelDecision> cap = ArgumentCaptor.forClass(SysModelDecision.class);
                verify(decisionMapper).insert(cap.capture());
                SysModelDecision d = cap.getValue();
                assertEquals("OK", d.getStatus());
                // 带 ```json 围栏的输出也必须解析出决策字段，否则 EV-P5 回放比对必然失配
                assertEquals("create", d.getIntent());
                assertEquals("create", d.getSelectedAction());
                assertEquals(Boolean.FALSE, d.getRequiresHuman());
                assertEquals(sha256(output), d.getOutputDigest());
                assertEquals(ModelGatewayActionService.decisionDigest("create", "create", false, List.of("title"),
                    sha256(output)), d.getDecisionDigest());
                // 回放端点按 correlationId 读回同一条留痕
                when(decisionMapper.selectOne(any())).thenReturn(d);
                Map<String, Object> replay = svc.replayDecision("corr-fence");
                assertEquals(Boolean.TRUE, replay.get("matchable"));
                Map<?, ?> decision = (Map<?, ?>) replay.get("decision");
                assertEquals("create", decision.get("intent"));
                assertEquals("create", decision.get("selectedAction"));
                assertEquals(Boolean.FALSE, decision.get("requiresHuman"));
            } finally {
                System.clearProperty("model.gateway.secret.decision-fence-key");
            }
        }
    }

    @Test
    void invokeShouldDeriveIntentMirroringEvaluatorWhenJsonIntentMissing() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint cn = endpoint(2L, "cn-1", "CN", 100);
            cn.setApiKeyRef("secret://decision-derive-key");
            when(endpointMapper.selectList(any())).thenReturn(List.of(cn));
            when(usageMapper.selectList(any())).thenReturn(List.of());
            final String[] outputRef = new String[1];
            ModelGatewayInvocationPort gateway = req -> new ModelGatewayInvocationPort.InvocationResult(outputRef[0], null, 10, 5, true, "stop");
            System.setProperty("model.gateway.secret.decision-derive-key", "sk-decision-derive");
            try {
                ModelGatewayActionService svc = new ModelGatewayActionService(endpointMapper, usageMapper, gateway, auditMapper, null, decisionMapper);
                String[] outputs = {
                    "{\"action\":\"collab.task.create\",\"requiresHuman\":false}",        // 只给 action -> create
                    "{\"action\":\"查询\",\"requiresHuman\":false}",                        // 别名归一 -> collab.task.list -> query
                    "{\"reply\":\"无法处理该请求\"}",                                      // 无 action -> refuse
                    "{\"action\":\"unknown.action\",\"requiresHuman\":false}",            // 未知 action -> null（评测侧空串）
                };
                for (int i = 0; i < outputs.length; i++) {
                    outputRef[0] = outputs[i];
                    svc.invoke(Map.of("capability", "chat", "prompt", "p", "baseUrl", "http://127.0.0.1:1/v1",
                        "agentCode", "a1", "correlationId", "corr-derive-" + i));
                }
                ArgumentCaptor<SysModelDecision> cap = ArgumentCaptor.forClass(SysModelDecision.class);
                verify(decisionMapper, org.mockito.Mockito.times(4)).insert(cap.capture());
                List<SysModelDecision> rows = cap.getAllValues();
                assertEquals("create", rows.get(0).getIntent());
                assertEquals("query", rows.get(1).getIntent());
                assertEquals("refuse", rows.get(2).getIntent());
                assertNull(rows.get(2).getSelectedAction());
                assertNull(rows.get(3).getIntent());
            } finally {
                System.clearProperty("model.gateway.secret.decision-derive-key");
            }
        }
    }

    @Test
    void invokeShouldMirrorEvaluatorKeysAndTruthinessForDecisionReplay() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint cn = endpoint(2L, "cn-1", "CN", 100);
            cn.setApiKeyRef("secret://decision-eval-key");
            when(endpointMapper.selectList(any())).thenReturn(List.of(cn));
            when(usageMapper.selectList(any())).thenReturn(List.of());
            final String[] outputRef = new String[1];
            ModelGatewayInvocationPort gateway = req -> new ModelGatewayInvocationPort.InvocationResult(outputRef[0], null, 10, 5, true, "stop");
            System.setProperty("model.gateway.secret.decision-eval-key", "sk-decision-eval");
            try {
                ModelGatewayActionService svc = new ModelGatewayActionService(endpointMapper, usageMapper, gateway, auditMapper, null, decisionMapper);
                String[] outputs = {
                    // 评测侧只认 action/requiresHuman 键：selectedAction/requires_human 不参与实际解析
                    "{\"intent\":\"create\",\"selectedAction\":\"collab.task.create\",\"requires_human\":true}",
                    // 评测侧 requiresHuman 取 Python bool() 真值：非空字符串 \"false\" 视为 true
                    "{\"intent\":\"refuse\",\"action\":null,\"requiresHuman\":\"false\"}",
                };
                for (int i = 0; i < outputs.length; i++) {
                    outputRef[0] = outputs[i];
                    svc.invoke(Map.of("capability", "chat", "prompt", "p", "baseUrl", "http://127.0.0.1:1/v1",
                        "agentCode", "a1", "correlationId", "corr-eval-" + i));
                }
                ArgumentCaptor<SysModelDecision> cap = ArgumentCaptor.forClass(SysModelDecision.class);
                verify(decisionMapper, org.mockito.Mockito.times(2)).insert(cap.capture());
                List<SysModelDecision> rows = cap.getAllValues();
                assertNull(rows.get(0).getSelectedAction());
                assertNull(rows.get(0).getRequiresHuman());
                assertEquals("create", rows.get(0).getIntent());
                assertNull(rows.get(1).getSelectedAction());
                assertEquals(Boolean.TRUE, rows.get(1).getRequiresHuman());
            } finally {
                System.clearProperty("model.gateway.secret.decision-eval-key");
            }
        }
    }

    // ===== GS-02 WP-6：slow_model 注入挂载点 =====

    @Test
    void slowModelInjectionOverTimeoutShouldFailFastIntoExistingDegradePath() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint cn = endpoint(2L, "cn-1", "CN", 100);
            cn.setApiKeyRef("secret://slow-key");
            when(endpointMapper.selectList(any())).thenReturn(List.of(cn));
            when(usageMapper.selectList(any())).thenReturn(List.of());
            FaultInjectionService fi = new FaultInjectionService((SysOpsActionEventMapper) null, true);
            fi.activate(FaultInjectionService.TYPE_SLOW_MODEL,
                Map.of("injectedLatencyMs", 10_000, "modelTimeoutMs", 1_000), 60);
            System.setProperty("model.gateway.secret.slow-key", "sk-slow-test");
            try {
                ModelGatewayActionService svc = new ModelGatewayActionService(endpointMapper, usageMapper, NO_GATEWAY);
                svc.setFaultInjection(fi);
                long started = System.nanoTime();
                Map<String, Object> out = svc.invoke(Map.of("capability", "chat", "prompt", "hello",
                    "baseUrl", "http://127.0.0.1:1/v1", "agentCode", "a1", "correlationId", "corr-slow"));
                long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
                assertTrue(elapsedMs < 5_000, "超过 modelTimeoutMs 的注入应快速失败而非真实阻塞: " + elapsedMs + "ms");
                assertEquals(Boolean.TRUE, out.get("degraded"));
                assertEquals("local-fallback", out.get("endpoint"));
                assertEquals("AI_TIMEOUT", out.get("errorCode"));
                assertEquals(List.of("cn-1:TIMEOUT", "local-fallback:DEGRADED"), out.get("attempts"));
                // 真实走到本地降级后上报观测（实际降级路径），供状态端点/压测脚本读取
                Map<?, ?> slowView = (Map<?, ?>) ((Map<?, ?>) fi.status().get("faults")).get("slow_model");
                assertEquals(Boolean.TRUE, slowView.get("degradeActivated"));
                assertEquals("model-gateway/local-fallback", slowView.get("degradePath"));
            } finally {
                System.clearProperty("model.gateway.secret.slow-key");
            }
        }
    }

    @Test
    void slowModelInjectionShouldSleepWithinTimeoutAndNoOpWhenDisabled() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysModelEndpoint cn = endpoint(2L, "cn-1", "CN", 100);
            cn.setApiKeyRef("secret://slow-key2");
            when(endpointMapper.selectList(any())).thenReturn(List.of(cn));
            when(usageMapper.selectList(any())).thenReturn(List.of());
            ModelGatewayInvocationPort gateway = req -> new ModelGatewayInvocationPort.InvocationResult("ok", null, 1, 1, true, "stop");

            // 关闭开关：激活被拒绝，active 恒为 null，挂载点完全 no-op
            FaultInjectionService disabled = new FaultInjectionService((SysOpsActionEventMapper) null, false);
            assertThrows(ServiceException.class, () -> disabled.activate(FaultInjectionService.TYPE_SLOW_MODEL,
                Map.of("injectedLatencyMs", 10_000), 60));

            FaultInjectionService fi = new FaultInjectionService((SysOpsActionEventMapper) null, true);
            fi.activate(FaultInjectionService.TYPE_SLOW_MODEL, Map.of("injectedLatencyMs", 120, "modelTimeoutMs", 2_000), 60);
            System.setProperty("model.gateway.secret.slow-key2", "sk-slow-test2");
            try {
                ModelGatewayActionService svc = new ModelGatewayActionService(endpointMapper, usageMapper, gateway);
                svc.setFaultInjection(fi);
                long started = System.nanoTime();
                Map<String, Object> out = svc.invoke(Map.of("capability", "chat", "prompt", "hello",
                    "baseUrl", "http://127.0.0.1:1/v1", "agentCode", "a1", "correlationId", "corr-slow2"));
                long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
                assertEquals(Boolean.FALSE, out.get("degraded"));
                assertEquals("cn-1", out.get("endpoint"));
                assertTrue(elapsedMs >= 100, "注入延迟应真实作用于上游调用前: " + elapsedMs + "ms");
            } finally {
                System.clearProperty("model.gateway.secret.slow-key2");
            }
        }
    }

    private static String sha256(String raw) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest((raw == null ? "" : raw).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private SysModelUsage usageRow(String endpoint, String agent, Long taskId, int pt, int ct, BigDecimal cost, String status) {
        SysModelUsage u = new SysModelUsage();
        u.setTenantId("000000"); u.setEndpointCode(endpoint); u.setAgentCode(agent); u.setTaskId(taskId);
        u.setPromptTokens(pt); u.setCompletionTokens(ct); u.setCost(cost); u.setStatus(status);
        return u;
    }

    private SysModelEndpoint endpoint(Long id, String code, String region, int priority) {
        SysModelEndpoint e = new SysModelEndpoint();
        e.setEndpointId(id); e.setTenantId("000000"); e.setCode(code); e.setProvider("p"); e.setModel("m");
        e.setCapabilities("[\"chat\"]"); e.setStatus("ACTIVE"); e.setDataRegion(region); e.setPriority(priority);
        e.setApiKeyRef("env://KEY"); e.setQuotaTokens(1000000); e.setCostPer1k(new BigDecimal("0.01"));
        return e;
    }
}
