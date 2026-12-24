package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysD8ContentGovernance;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysD8ContentGovernanceMapper;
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

/** D8-01-01 内容治理：AI 草稿边界、XSS 拦截、幂等与人工审核事件。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class D8ContentActionServiceTest {

    @Mock SysD8ContentGovernanceMapper mapper;
    @Mock SysEventOutboxMapper outboxMapper;

    private D8ContentActionService service() {
        return new D8ContentActionService(mapper, new D8ActionSupport(outboxMapper, new ObjectMapper()));
    }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L);
        u.setTenantId("000000");
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    @Test
    void aiDraftShouldStayDraftAndEmitEvent() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:notice:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            Map<String, Object> out = service().draft("ARTICLE", "制度解读", "摘要", "制度", "COL-1", "req-1", true);
            assertEquals("DRAFT", out.get("status"));
            assertEquals("AI_DRAFT", out.get("origin"));
            ArgumentCaptor<SysD8ContentGovernance> cap = ArgumentCaptor.forClass(SysD8ContentGovernance.class);
            verify(mapper).insert(cap.capture());
            assertEquals("制度解读", cap.getValue().getTitle());
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D8ContentDrafted", ev.getValue().getEventType());
        }
    }

    @Test
    void xssScriptShouldBeBlocked() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:notice:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().draft("ARTICLE", "<script>alert(1)</script>", "s", "", "", "req-x", false));
            assertTrue(ex.getMessage().contains("D8_CONTENT_XSS_BLOCKED"));
            verify(mapper, never()).insert(any(SysD8ContentGovernance.class));
        }
    }

    @Test
    void aiPublishShouldBeRejected() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:notice:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().review(1L, "PUBLISH", "由 AI 发布", true));
            assertTrue(ex.getMessage().contains("D8_CONTENT_AI_PUBLISH_FORBIDDEN"));
            verify(mapper, never()).updateById(any(SysD8ContentGovernance.class));
        }
    }

    @Test
    void humanReviewShouldPublishAndEmitEvent() {
        SysD8ContentGovernance row = new SysD8ContentGovernance();
        row.setId(9L);
        row.setTenantId("000000");
        row.setContentType("CAROUSEL");
        row.setTitle("轮播");
        row.setStatus("DRAFT");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("carousel:manage"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectById(9L)).thenReturn(row);
            Map<String, Object> out = service().review(9L, "PUBLISH", "审核通过", false);
            assertEquals("PUBLISHED", out.get("status"));
            ArgumentCaptor<SysEventOutbox> ev = ArgumentCaptor.forClass(SysEventOutbox.class);
            verify(outboxMapper).insert(ev.capture());
            assertEquals("D8ContentPublished", ev.getValue().getEventType());
        }
    }

    @Test
    void duplicateRequestKeyShouldReturnExisting() {
        SysD8ContentGovernance row = new SysD8ContentGovernance();
        row.setId(7L);
        row.setTenantId("000000");
        row.setContentType("ARTICLE");
        row.setTitle("已有草稿");
        row.setStatus("DRAFT");
        row.setOrigin("AI_DRAFT");
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:notice:add"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectOne(any())).thenReturn(row);
            Map<String, Object> out = service().draft("ARTICLE", "已有草稿", "", "", "", "req-dup", true);
            assertEquals(7L, out.get("id"));
            assertEquals(true, out.get("idempotent"));
            verify(mapper, never()).insert(any(SysD8ContentGovernance.class));
        }
    }
}
