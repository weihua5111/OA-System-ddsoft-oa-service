package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysWorkbenchLayout;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.flowengine.system.mapper.SysWorkbenchLayoutMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D2-01-01 工作台双轨：统一数据源、越权组件拦截、幂等保存与 AI 视图固化。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class WorkbenchActionServiceTest {

    @Mock SysWorkbenchLayoutMapper mapper;
    @Mock SysEventOutboxMapper outboxMapper;

    private WorkbenchActionService service() {
        return new WorkbenchActionService(mapper, outboxMapper, new ObjectMapper());
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    @Test
    void cardsShouldExposeUnifiedDataSource() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("workbench:layout:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            @SuppressWarnings("unchecked")
            List<String> cards = (List<String>) service().cards().get("cards");
            assertEquals(List.of("backlog", "calendar", "message", "quickApp", "aiSuggestion"), cards);
        }
    }

    @Test
    void saveShouldRejectUnauthorizedComponent() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("workbench:layout:save"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            String json = "[{\"component\":\"secretAdminWidget\"}]";
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().save("CLASSIC", json, "k1"));
            assertTrue(ex.getMessage().contains("D2_WORKBENCH_CARD_DENIED"));
            verify(mapper, never()).insert(any(SysWorkbenchLayout.class));
            verify(outboxMapper, never()).insert(any(SysEventOutbox.class));
        }
    }

    @Test
    void saveShouldBeIdempotentByRequestKey() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            LoginUser u = user("workbench:layout:save");
            login.when(LoginHelper::getLoginUser).thenReturn(u);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysWorkbenchLayout existing = new SysWorkbenchLayout();
            existing.setId(9L);
            existing.setTenantId("000000");
            existing.setViewMode("AI");
            existing.setCardsJson("[{\"component\":\"backlog\"}]");
            when(mapper.selectOne(any())).thenReturn(existing);
            Map<String, Object> out = service().save("AI", "[{\"component\":\"backlog\"}]", "k2");
            assertEquals(true, out.get("idempotent"));
            verify(mapper, never()).insert(any(SysWorkbenchLayout.class));
        }
    }

    @Test
    void pinShouldCopyAiViewToClassicAndEmitEvent() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("workbench:layout:save"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysWorkbenchLayout ai = new SysWorkbenchLayout();
            ai.setId(3L);
            ai.setTenantId("000000");
            ai.setViewMode("AI");
            ai.setCardsJson("[{\"component\":\"aiSuggestion\"},{\"component\":\"backlog\"}]");
            when(mapper.selectOne(any())).thenReturn(null, ai, null);
            Map<String, Object> out = service().pin("k3");
            assertEquals("CLASSIC", out.get("viewMode"));
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> cards = (List<Map<String, Object>>) out.get("cards");
            assertEquals(2, cards.size());
            assertEquals("aiSuggestion", cards.get(0).get("component"));
            verify(outboxMapper).insert(any(SysEventOutbox.class));
        }
    }
}
