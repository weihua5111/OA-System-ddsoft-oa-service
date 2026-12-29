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
 * W1 {@link WorkflowFormPrefillActionExtension} 单测：精确匹配、租户/身份拒绝、
 * 注册表/处理器缺失快速失败、委派上下文与空结果归一化（写法对齐 WorkflowReadActionExtensionTest）。
 */
@Tag("local")
@Tag("dev")
class WorkflowFormPrefillActionExtensionTest {

    private static final String ACTION = "workflow.form.prefill";

    private static <T> ObjectProvider<T> provider(T target) {
        return new ObjectProvider<>() {
            @Override
            public T getIfAvailable() {
                return target;
            }
        };
    }

    @Test
    void supportsOnlyExactPrefillAction() {
        WorkflowFormPrefillActionExtension ext = new WorkflowFormPrefillActionExtension(provider(null));
        assertTrue(ext.supports(ACTION));
        assertFalse(ext.supports(null));
        assertFalse(ext.supports("workflow.form.prefill "));
        assertFalse(ext.supports("workflow.todo.list"));
        assertFalse(ext.supports("workflow.precheck"));
    }

    @Test
    void executeRejectsUnsupportedActionTenantMismatchAndMissingUser() {
        WorkflowFormPrefillActionExtension ext = new WorkflowFormPrefillActionExtension(provider(null));
        IllegalArgumentException bad = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("workflow.todo.list", Map.of(), "000000", 1L));
        assertTrue(bad.getMessage().contains("WORKFLOW_FORM_PREFILL_UNSUPPORTED_ACTION"));

        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            RuntimeException cross = assertThrows(RuntimeException.class,
                    () -> ext.execute(ACTION, Map.of(), "999999", 1L));
            assertTrue(cross.getMessage().contains("TENANT_CROSS_DENIED"), cross.getMessage());

            IllegalArgumentException noUser = assertThrows(IllegalArgumentException.class,
                    () -> ext.execute(ACTION, Map.of(), "000000", null));
            assertTrue(noUser.getMessage().contains("缺少当前员工身份"));
        }
    }

    @Test
    void executeFailsClosedWhenRegistryOrHandlerUnavailable() {
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");

            WorkflowFormPrefillActionExtension missingRegistry =
                    new WorkflowFormPrefillActionExtension(provider(null));
            IllegalStateException noReg = assertThrows(IllegalStateException.class,
                    () -> missingRegistry.execute(ACTION, Map.of(), "000000", 7L));
            assertTrue(noReg.getMessage().contains("WORKFLOW_FORM_PREFILL_REGISTRY_UNAVAILABLE"));

            CapabilityRegistry registry = mock(CapabilityRegistry.class);
            when(registry.find(ACTION)).thenReturn(null);
            WorkflowFormPrefillActionExtension missingHandler =
                    new WorkflowFormPrefillActionExtension(provider(registry));
            IllegalStateException noHandler = assertThrows(IllegalStateException.class,
                    () -> missingHandler.execute(ACTION, Map.of(), "000000", 7L));
            assertTrue(noHandler.getMessage().contains("WORKFLOW_FORM_PREFILL_HANDLER_UNAVAILABLE"));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void executeDelegatesWithTenantUserAdminFlagAndNormalizesNullResult() {
        CapabilityRegistry registry = mock(CapabilityRegistry.class);
        WaCapabilityHandler handler = mock(WaCapabilityHandler.class);
        when(registry.find(ACTION)).thenReturn(handler);
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("dataReady", true);
        when(handler.execute(any(CapabilityContext.class), any())).thenReturn(expected);

        WorkflowFormPrefillActionExtension ext = new WorkflowFormPrefillActionExtension(provider(registry));
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class);
             MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            login.when(LoginHelper::isAdmin).thenReturn(true);

            Map<String, Object> out = ext.execute(ACTION, Map.of("text", "采购20台电脑"), "000000", 9L);
            assertSame(expected, out);
            ArgumentCaptor<CapabilityContext> ctx = ArgumentCaptor.forClass(CapabilityContext.class);
            verify(handler).execute(ctx.capture(), any());
            assertEquals("000000", ctx.getValue().tenantId());
            assertEquals(9L, ctx.getValue().userId());
            assertTrue(ctx.getValue().admin());
            assertEquals("action-gateway", ctx.getValue().ip());

            // 入参为 null 时归一化为空 Map；handler 返回 null 时归一化为空 Map
            when(handler.execute(any(CapabilityContext.class), any())).thenReturn(null);
            Map<String, Object> empty = ext.execute(ACTION, null, "000000", 9L);
            assertTrue(empty.isEmpty());

            // LoginHelper 异常时管理员标识静默降级为 false
            login.when(LoginHelper::isAdmin).thenThrow(new IllegalStateException("no login context"));
            when(handler.execute(any(CapabilityContext.class), any())).thenReturn(expected);
            ext.execute(ACTION, Map.of(), "000000", 9L);
            ArgumentCaptor<CapabilityContext> ctx2 = ArgumentCaptor.forClass(CapabilityContext.class);
            verify(handler, org.mockito.Mockito.atLeastOnce()).execute(ctx2.capture(), any());
            assertFalse(ctx2.getAllValues().get(ctx2.getAllValues().size() - 1).admin());
        }
    }
}
