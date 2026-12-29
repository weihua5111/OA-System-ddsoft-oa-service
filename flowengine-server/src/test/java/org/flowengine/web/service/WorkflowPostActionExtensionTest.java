package org.flowengine.web.service;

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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

/**
 * W4 {@link WorkflowPostActionExtension} 契约测试：精确匹配两个 post action、
 * 租户/身份拒绝、注册表/处理器缺失 fail-closed、委派上下文与空结果归一化。
 */
@Tag("local")
@Tag("dev")
class WorkflowPostActionExtensionTest {

    private static final List<String> SUPPORTED = List.of(
            "workflow.post.dispatch", "workflow.post.status");

    private static <T> ObjectProvider<T> provider(T target) {
        return new ObjectProvider<>() {
            @Override
            public T getIfAvailable() {
                return target;
            }
        };
    }

    @Test
    void supportsDeclaredPostActionsOnly() {
        WorkflowPostActionExtension ext = new WorkflowPostActionExtension(provider(null));
        for (String code : SUPPORTED) {
            assertTrue(ext.supports(code), code);
        }
        assertFalse(ext.supports(null));
        assertFalse(ext.supports("workflow.post.dispatch "));
        assertFalse(ext.supports("workflow.todo.list"));
        assertFalse(ext.supports("workflow.post.unknown"));
    }

    @Test
    void executeRejectsUnsupportedActionTenantMismatchAndMissingUser() {
        WorkflowPostActionExtension ext = new WorkflowPostActionExtension(provider(null));
        IllegalArgumentException bad = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("workflow.todo.list", Map.of(), "000000", 1L));
        assertTrue(bad.getMessage().contains("WORKFLOW_POST_UNSUPPORTED_ACTION"));

        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            RuntimeException cross = assertThrows(RuntimeException.class,
                    () -> ext.execute("workflow.post.dispatch", Map.of(), "999999", 1L));
            assertTrue(cross.getMessage().contains("TENANT_CROSS_DENIED"), cross.getMessage());

            IllegalArgumentException noUser = assertThrows(IllegalArgumentException.class,
                    () -> ext.execute("workflow.post.status", Map.of(), "000000", null));
            assertTrue(noUser.getMessage().contains("缺少当前员工身份"));
        }
    }

    @Test
    void executeFailsClosedWhenRegistryOrHandlerUnavailable() {
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");

            WorkflowPostActionExtension missingRegistry =
                    new WorkflowPostActionExtension(provider(null));
            IllegalStateException noReg = assertThrows(IllegalStateException.class,
                    () -> missingRegistry.execute("workflow.post.dispatch", Map.of(), "000000", 7L));
            assertTrue(noReg.getMessage().contains("WORKFLOW_POST_REGISTRY_UNAVAILABLE"));

            CapabilityRegistry registry = mock(CapabilityRegistry.class);
            when(registry.find("workflow.post.status")).thenReturn(null);
            WorkflowPostActionExtension missingHandler =
                    new WorkflowPostActionExtension(provider(registry));
            IllegalStateException noHandler = assertThrows(IllegalStateException.class,
                    () -> missingHandler.execute("workflow.post.status", Map.of(), "000000", 7L));
            assertTrue(noHandler.getMessage().contains("WORKFLOW_POST_HANDLER_UNAVAILABLE"));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void executeDelegatesWithTenantUserAdminFlagAndNormalizesNullResult() {
        CapabilityRegistry registry = mock(CapabilityRegistry.class);
        WaCapabilityHandler handler = mock(WaCapabilityHandler.class);
        when(registry.find(any())).thenReturn(handler);
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("dataReady", true);
        when(handler.execute(any(CapabilityContext.class), any())).thenReturn(expected);

        WorkflowPostActionExtension ext = new WorkflowPostActionExtension(provider(registry));
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            login.when(LoginHelper::isAdmin).thenReturn(true);

            Map<String, Object> out = ext.execute("workflow.post.dispatch", Map.of("limit", 10),
                    "000000", 9L);
            assertSame(expected, out);
            ArgumentCaptor<CapabilityContext> ctx = ArgumentCaptor.forClass(CapabilityContext.class);
            verify(handler).execute(ctx.capture(), any());
            assertEquals("000000", ctx.getValue().tenantId());
            assertEquals(9L, ctx.getValue().userId());
            assertTrue(ctx.getValue().admin());
            assertEquals("action-gateway", ctx.getValue().ip());

            when(handler.execute(any(CapabilityContext.class), any())).thenReturn(null);
            Map<String, Object> empty = ext.execute("workflow.post.status", null, "000000", 9L);
            assertTrue(empty.isEmpty());
        }
    }
}
