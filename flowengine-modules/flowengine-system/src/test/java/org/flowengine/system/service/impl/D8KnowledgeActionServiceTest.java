package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysD8KnowledgeGovernance;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD8KnowledgeGovernanceMapper;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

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

/** D8-05-01 知识治理：草稿隐私、来源可追溯、过期权限与检索隔离。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D8KnowledgeActionServiceTest {

    @Mock SysD8KnowledgeGovernanceMapper mapper;
    @Mock SysEventOutboxMapper outboxMapper;

    private D8KnowledgeActionService service() {
        return new D8KnowledgeActionService(mapper, new D8ActionSupport(outboxMapper, new ObjectMapper()));
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    @Test
    void draftShouldBePrivateAndRejectScript() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("ai:knowledge:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().draft("NOTE", "N-1", "标题", "<script>x</script>", "req-x"));
            assertTrue(ex.getMessage().contains("D8_KNOWLEDGE_XSS_BLOCKED"));
            Map<String, Object> out = service().draft("NOTE", "N-1", "标题", "摘要", "req-ok");
            assertEquals("DRAFT", out.get("status"));
            assertEquals("PRIVATE", out.get("visibility"));
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D8KnowledgeDrafted", ev.getValue().getEventType());
        }
    }

    @Test
    void registerShouldRequireSourceTrace() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("ai:knowledge:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().register("POLICY", "POL-9", "v2", "TENANT", "无来源信息", "req-t"));
            assertTrue(ex.getMessage().contains("D8_KNOWLEDGE_TRACE_REQUIRED"));
            verify(mapper, never()).insert(any(SysD8KnowledgeGovernance.class));
        }
    }

    @Test
    void registerShouldPersistTraceAndEvent() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("ai:knowledge:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().register("POLICY", "POL-9", "v2", "TENANT",
                    "source=POL-9 version=v2 owner=finance", "req-ok");
            assertEquals("ACTIVE", out.get("status"));
            assertEquals("TENANT", out.get("visibility"));
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D8KnowledgeRegistered", ev.getValue().getEventType());
        }
    }

    @Test
    void expireShouldRejectNonOwner() {
        SysD8KnowledgeGovernance row = new SysD8KnowledgeGovernance();
        row.setId(6L);
        row.setTenantId("000000");
        row.setOwnerId(99L);
        row.setVisibility("PRIVATE");
        row.setStatus("ACTIVE");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("ai:knowledge:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectById(6L)).thenReturn(row);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().expire(6L, "过期", "req-exp"));
            assertTrue(ex.getMessage().contains("D8_KNOWLEDGE_PRIVATE_DENIED"));
            verify(mapper, never()).updateById(any(SysD8KnowledgeGovernance.class));
        }
    }
}
