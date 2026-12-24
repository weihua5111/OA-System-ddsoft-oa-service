package org.flowengine.system.service.impl;

import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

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
            assertEquals(Boolean.TRUE, reg.get("parity"));
            assertEquals(14, reg.get("passed"));
            Map<String, Object> route = service().routeLegacy("knowledge", "corr-1");
            assertEquals("kernel", route.get("delegate"));
            assertEquals("/knowledge/docs", route.get("kernelEndpoint"));
            assertEquals("corr-1", route.get("correlationId"));
            assertEquals(Boolean.TRUE, route.get("legacyPageIntact"));
            assertTrue(assertThrows(ServiceException.class, () -> service().routeLegacy("unknown", null)).getMessage().contains("AI_COMPAT_FEATURE_UNKNOWN"));
        }
    }
}
