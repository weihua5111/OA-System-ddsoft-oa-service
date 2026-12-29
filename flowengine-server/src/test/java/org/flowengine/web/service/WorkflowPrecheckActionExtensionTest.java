package org.flowengine.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.Map;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.flowengine.workai.infrastructure.capability.CapabilityRegistry;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.beans.factory.ObjectProvider;

/** {@link WorkflowPrecheckActionExtension} 动作码精确匹配、租户/身份校验、缺装配失败与委派。 */
@Tag("local")
@Tag("dev")
class WorkflowPrecheckActionExtensionTest {

    private static <T> ObjectProvider<T> provider(T target) {
        return new ObjectProvider<>() {
            @Override
            public T getIfAvailable() {
                return target;
            }
        };
    }

    @Test
    void supportsOnlyPrecheckAction() {
        WorkflowPrecheckActionExtension ext = new WorkflowPrecheckActionExtension(provider(null));
        assertTrue(ext.supports("workflow.precheck"));
        assertFalse(ext.supports("workflow.task.brief"));
        assertFalse(ext.supports("workflow.precheck "));
        assertFalse(ext.supports(null));
    }

    @Test
    void executeRejectsUnsupportedTenantMismatchAndMissingUser() {
        WorkflowPrecheckActionExtension ext = new WorkflowPrecheckActionExtension(provider(null));
        IllegalArgumentException bad = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("workflow.task.brief", Map.of(), "000000", 1L));
        assertTrue(bad.getMessage().contains("WORKFLOW_PRECHECK_UNSUPPORTED_ACTION"));

        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            RuntimeException cross = assertThrows(RuntimeException.class,
                    () -> ext.execute("workflow.precheck", Map.of(), "999999", 1L));
            assertTrue(cross.getMessage().contains("TENANT_CROSS_DENIED"), cross.getMessage());

            IllegalArgumentException noUser = assertThrows(IllegalArgumentException.class,
                    () -> ext.execute("workflow.precheck", Map.of(), "000000", null));
            assertTrue(noUser.getMessage().contains("缺少当前员工身份"));
        }
    }

    @Test
    void executeFailsClosedWhenRegistryOrHandlerUnavailable() {
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");

            WorkflowPrecheckActionExtension noRegistry =
                    new WorkflowPrecheckActionExtension(provider(null));
            IllegalStateException noReg = assertThrows(IllegalStateException.class,
                    () -> noRegistry.execute("workflow.precheck", Map.of(), "000000", 7L));
            assertTrue(noReg.getMessage().contains("WORKFLOW_PRECHECK_REGISTRY_UNAVAILABLE"));

            CapabilityRegistry registry = mock(CapabilityRegistry.class);
            when(registry.find("workflow.precheck")).thenReturn(null);
            WorkflowPrecheckActionExtension noHandler =
                    new WorkflowPrecheckActionExtension(provider(registry));
            IllegalStateException noH = assertThrows(IllegalStateException.class,
                    () -> noHandler.execute("workflow.precheck", Map.of(), "000000", 7L));
            assertTrue(noH.getMessage().contains("WORKFLOW_PRECHECK_HANDLER_UNAVAILABLE"));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void executeDelegatesWithContextAndNormalizesNullResult() {
        CapabilityRegistry registry = mock(CapabilityRegistry.class);
        WaCapabilityHandler handler = mock(WaCapabilityHandler.class);
        when(registry.find("workflow.precheck")).thenReturn(handler);
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("dataReady", true);
        when(handler.execute(any(CapabilityContext.class), any())).thenReturn(expected);

        WorkflowPrecheckActionExtension ext = new WorkflowPrecheckActionExtension(provider(registry));
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            login.when(LoginHelper::isAdmin).thenReturn(false);

            Map<String, Object> out = ext.execute("workflow.precheck", Map.of("amount", 100),
                    "000000", 9L);
            assertSame(expected, out);
            ArgumentCaptor<CapabilityContext> ctx = ArgumentCaptor.forClass(CapabilityContext.class);
            verify(handler).execute(ctx.capture(), any());
            assertEquals("000000", ctx.getValue().tenantId());
            assertEquals(9L, ctx.getValue().userId());
            assertFalse(ctx.getValue().admin());
            assertEquals("action-gateway", ctx.getValue().ip());

            when(handler.execute(any(CapabilityContext.class), any())).thenReturn(null);
            Map<String, Object> empty = ext.execute("workflow.precheck", null, "000000", 9L);
            assertTrue(empty.isEmpty());
        }
    }
}
