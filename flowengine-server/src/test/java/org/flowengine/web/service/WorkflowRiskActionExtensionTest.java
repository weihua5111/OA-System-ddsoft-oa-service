package org.flowengine.web.service;

import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.service.OaActionGateway;
import org.flowengine.workai.infrastructure.capability.CapabilityRegistry;
import org.flowengine.workai.infrastructure.capability.handlers.WorkflowAutoApproveCapability;
import org.flowengine.workai.infrastructure.capability.handlers.WorkflowAutoApproveRollbackCapability;
import org.flowengine.workai.infrastructure.capability.handlers.WorkflowRouteEvaluateCapability;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * W3 {@link WorkflowRiskActionExtension} 单测：精确 supports、租户/用户校验、
 * 经 CapabilityRegistry 委派、apply 经 OaActionGateway 审批一次（系统账号 0）、rollback 委派。
 */
@Tag("dev")
@Tag("local")
class WorkflowRiskActionExtensionTest {

    private CapabilityRegistry registry;
    private WorkflowRouteEvaluateCapability routeHandler;
    private WorkflowAutoApproveCapability applyHandler;
    private WorkflowAutoApproveRollbackCapability rollbackHandler;
    @SuppressWarnings("unchecked")
    private ObjectProvider<CapabilityRegistry> registryProvider;
    @SuppressWarnings("unchecked")
    private ObjectProvider<OaActionGateway> gateways;
    @SuppressWarnings("unchecked")
    private ObjectProvider<org.springframework.transaction.PlatformTransactionManager> txManagers;
    private WorkflowRiskActionExtension extension;

    private MockedStatic<TenantHelper> tenantMock;
    private MockedStatic<LoginHelper> loginMock;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        registry = mock(CapabilityRegistry.class);
        routeHandler = mock(WorkflowRouteEvaluateCapability.class);
        applyHandler = mock(WorkflowAutoApproveCapability.class);
        rollbackHandler = mock(WorkflowAutoApproveRollbackCapability.class);

        registryProvider = mock(ObjectProvider.class);
        gateways = mock(ObjectProvider.class);
        txManagers = mock(ObjectProvider.class);
        when(registryProvider.getIfAvailable()).thenReturn(registry);
        when(registry.find("workflow.route.evaluate")).thenReturn(routeHandler);
        when(registry.find("workflow.autoapprove.apply")).thenReturn(applyHandler);
        when(registry.find("workflow.autoapprove.rollback")).thenReturn(rollbackHandler);

        extension = new WorkflowRiskActionExtension(registryProvider, gateways, txManagers);

        tenantMock = mockStatic(TenantHelper.class);
        tenantMock.when(TenantHelper::getTenantId).thenReturn("000000");
        tenantMock.when(() -> TenantHelper.dynamic(anyString(), any(Supplier.class)))
                .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(1)).get());

        loginMock = mockStatic(LoginHelper.class);
        loginMock.when(LoginHelper::isAdmin).thenReturn(false);
    }

    @AfterEach
    void tearDown() {
        loginMock.close();
        tenantMock.close();
    }

    @Test
    void supportsExactlyThreeCodes() {
        assertTrue(extension.supports("workflow.route.evaluate"));
        assertTrue(extension.supports("workflow.autoapprove.apply"));
        assertTrue(extension.supports("workflow.autoapprove.rollback"));
        assertFalse(extension.supports("workflow.task.approve"));
        assertFalse(extension.supports("workflow.instance.withdraw"));
        assertFalse(extension.supports(null));
        assertEquals(Set.of("workflow.route.evaluate", "workflow.autoapprove.apply",
                "workflow.autoapprove.rollback"), WorkflowRiskActionExtension.supportedCodes());
    }

    @Test
    void unsupportedActionRejected() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> extension.execute("workflow.task.reject", Map.of(), "000000", 7L));
        assertTrue(ex.getMessage().contains("WORKFLOW_RISK_UNSUPPORTED_ACTION"));
    }

    @Test
    void missingTenantRejected() {
        assertThrows(ServiceException.class,
                () -> extension.execute("workflow.route.evaluate", Map.of(), null, 7L));
    }

    @Test
    void crossTenantRejected() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> extension.execute("workflow.route.evaluate", Map.of(), "999999", 7L));
        assertTrue(ex.getMessage().contains("TENANT_CROSS_DENIED"));
    }

    @Test
    void missingUserRejected() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> extension.execute("workflow.route.evaluate", Map.of(), "000000", null));
        assertTrue(ex.getMessage().contains("员工身份"));
    }

    @Test
    void missingHandlerFailsFast() {
        when(registry.find("workflow.route.evaluate")).thenReturn(null);
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> extension.execute("workflow.route.evaluate", Map.of(), "000000", 7L));
        assertTrue(ex.getMessage().contains("HANDLER_UNAVAILABLE"));
    }

    @Test
    void routeEvaluateDelegatesToHandlerViaRegistry() {
        when(routeHandler.execute(any(CapabilityContext.class), anyMap()))
                .thenReturn(Map.of("riskLevel", "LOW"));

        Map<String, Object> out = extension.execute("workflow.route.evaluate",
                Map.of("amount", 100), "000000", 7L);

        assertEquals("LOW", out.get("riskLevel"));
        verify(registry).find("workflow.route.evaluate");
        verify(routeHandler).execute(any(CapabilityContext.class), anyMap());
    }

    @Test
    void applyDelegatesApprovalToGatewayAsSystemUser() {
        when(applyHandler.apply(any(CapabilityContext.class), anyMap(),
                any(WorkflowAutoApproveCapability.ApprovalExecutor.class)))
                .thenReturn(Map.of("decision", "AUTO_APPROVED"));
        OaActionGateway gateway = mock(OaActionGateway.class);
        when(gateways.getIfAvailable()).thenReturn(gateway);

        Map<String, Object> out = extension.execute("workflow.autoapprove.apply",
                Map.of("taskId", "T1", "amount", 100), "000000", 7L);

        assertEquals("AUTO_APPROVED", out.get("decision"));
        verify(registry).find("workflow.autoapprove.apply");
        ArgumentCaptor<WorkflowAutoApproveCapability.ApprovalExecutor> executorCap =
                ArgumentCaptor.forClass(WorkflowAutoApproveCapability.ApprovalExecutor.class);
        verify(applyHandler).apply(any(CapabilityContext.class), anyMap(), executorCap.capture());

        // 扩展传入的审批执行器最终调用既有 OaActionGateway.approveTask，系统账号 0
        executorCap.getValue().approve(0L, "T1", "[自动直通] policyVersion=smart-route-v1 recordId=R1");
        verify(gateway).approveTask(org.mockito.ArgumentMatchers.eq(0L),
                org.mockito.ArgumentMatchers.eq("T1"),
                org.mockito.ArgumentMatchers.contains("smart-route-v1"),
                org.mockito.ArgumentMatchers.isNull());
    }

    @Test
    void rollbackDelegatesToHandlerViaRegistry() {
        when(rollbackHandler.execute(any(CapabilityContext.class), anyMap()))
                .thenReturn(Map.of("status", "ROLLED_BACK_RECORDED", "rolledBack", false));

        Map<String, Object> out = extension.execute("workflow.autoapprove.rollback",
                Map.of("recordId", "R1", "reason", "人工复核"), "000000", 7L);

        assertEquals("ROLLED_BACK_RECORDED", out.get("status"));
        verify(registry).find("workflow.autoapprove.rollback");
        verify(rollbackHandler).execute(any(CapabilityContext.class), anyMap());
    }
}
