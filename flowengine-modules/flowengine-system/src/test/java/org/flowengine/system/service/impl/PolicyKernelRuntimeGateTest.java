package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysPolicyDecisionLog;
import org.flowengine.system.domain.SysPolicyDefinition;
import org.flowengine.system.mapper.SysPolicyDecisionLogMapper;
import org.flowengine.system.mapper.SysPolicyDefinitionMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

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

/** D1-05-01/02：Policy Kernel 运行时决策入口（Action Gateway 调用）与决策日志落库。 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
@Tag("local")
class PolicyKernelRuntimeGateTest {

    @Mock SysPolicyDefinitionMapper policyMapper;
    @Mock SysPolicyDecisionLogMapper logMapper;

    private PolicyKernelActionService service() {
        return new PolicyKernelActionService(policyMapper, logMapper, new ObjectMapper());
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setDeptId(2L);
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    @Test
    void decideRuntimeWritesDecisionLogForNonConfigUserWhileDecideStaysAdminBound() {
        when(policyMapper.selectList(any())).thenReturn(List.of());
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> request = Map.of(
                "action", "collab.task.complete",
                "permission", "system:action:invoke",
                "correlationId", "req-1");
            Map<String, Object> out = service().decideRuntime(request);
            assertEquals("ALLOW", out.get("decision"));
            assertEquals("legacy_rbac_allow", out.get("reason"));
            ArgumentCaptor<SysPolicyDecisionLog> cap = ArgumentCaptor.forClass(SysPolicyDecisionLog.class);
            verify(logMapper).insert(cap.capture());
            assertEquals("collab.task.complete", cap.getValue().getAction());
            assertEquals("ALLOW", cap.getValue().getDecision());
            assertEquals("legacy.rbac", cap.getValue().getPolicyCode());
            assertEquals("req-1", cap.getValue().getCorrelationId());
            assertEquals(1L, cap.getValue().getSubjectId());

            // 管理端 decide 仍要求 system:config:list（运行时入口不削弱控制台边界）
            assertThrows(ServiceException.class, () -> service().decide(request));
        }
    }

    @Test
    void decideRuntimeEvaluatesActivePolicyDslAndLogsDeny() {
        SysPolicyDefinition p = new SysPolicyDefinition();
        p.setPolicyId(5L);
        p.setTenantId("000000");
        p.setCode("deny.collab.task");
        p.setVersion("1.2.0");
        p.setPriority(10);
        p.setEffect("DENY");
        p.setStatus("ACTIVE");
        p.setDslJson("{\"actions\":[\"collab.task.create\"]}");
        when(policyMapper.selectList(any())).thenReturn(List.of(p));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().decideRuntime(Map.of(
                "action", "collab.task.create", "permission", "system:action:invoke"));
            assertEquals("DENY", out.get("decision"));
            assertEquals("policy denied", out.get("reason"));
            assertEquals("deny.collab.task@1.2.0", out.get("policy"));
            ArgumentCaptor<SysPolicyDecisionLog> cap = ArgumentCaptor.forClass(SysPolicyDecisionLog.class);
            verify(logMapper).insert(cap.capture());
            assertEquals("DENY", cap.getValue().getDecision());
            assertEquals("deny.collab.task", cap.getValue().getPolicyCode());
        }
    }

    @Test
    void rbacCheckRuntimeAndFieldMaskRuntimeWorkForNonConfigUser() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:action:invoke"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> rbac = service().rbacCheckRuntime("system:action:invoke", Map.of());
            assertEquals(Boolean.TRUE, rbac.get("allowed"));
            Map<String, Object> masked = service().fieldMaskRuntime(List.of("phone", "title"));
            assertEquals(List.of("phone"), masked.get("maskedFields"));
            assertEquals("***", ((Map<?, ?>) masked.get("fields")).get("phone"));
            assertEquals("<authorized>", ((Map<?, ?>) masked.get("fields")).get("title"));
            assertTrue(assertThrows(ServiceException.class,
                () -> service().rbacCheck("system:action:invoke", Map.of())).getMessage().contains("POLICY_FORBIDDEN"));
        }
    }
}
