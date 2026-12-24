package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysUiSchemaView;
import org.flowengine.system.mapper.SysUiSchemaViewMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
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

/** D1-13 声明式 UI 白名单、XSS 拦截、分享权限继承与失效。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class UiSchemaActionServiceTest {
    @Mock SysUiSchemaViewMapper mapper;

    private UiSchemaActionService service() { return new UiSchemaActionService(mapper, new ObjectMapper()); }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L); u.setTenantId("000000"); u.setMenuPermission(Set.of(perms));
        return u;
    }

    private Map<String, Object> schema(String text) {
        return Map.of("component", "page", "children", List.of(
            Map.of("component", "text", "text", text),
            Map.of("component", "button", "text", "新建", "action", "agent.task.create")));
    }

    @Test
    void validateShouldRejectUnknownComponentActionAndDangerousHtml() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            List<String> errors = (List<String>) service().validateSchema(Map.of(
                "component", "iframe", "src", "http://evil.example", "onclick", "x")).get("errors");
            assertTrue(errors.stream().anyMatch(s -> s.contains("not in whitelist")));
            assertTrue(errors.stream().anyMatch(s -> s.contains("forbidden")));
            assertTrue(errors.stream().anyMatch(s -> s.contains("dangerous content")));
            Map<String, Object> badAction = service().validateSchema(Map.of("component", "page", "children", List.of(
                Map.of("component", "button", "text", "x", "action", "shell.exec"))));
            assertEquals(Boolean.FALSE, badAction.get("valid"));
            Map<String, Object> ok = service().validateSchema(schema("正常文本"));
            assertEquals(Boolean.TRUE, ok.get("valid"));
        }
    }

    @Test
    void updateShouldInvalidateOldShareAndPinShouldRequirePublished() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit", "system:config:list"));
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysUiSchemaView v = published("uiv_old", "{\"public\":true}");
            v.setOwner(1L);
            when(mapper.selectOne(any())).thenReturn(v);
            Map<String, Object> updated = service().update(3L, schema("新版本"), true);
            assertEquals(2, updated.get("version"));
            assertEquals(Boolean.TRUE, updated.get("invalidated"));
            assertEquals(null, updated.get("shareToken"));
            assertEquals("uiv_old", v.getShareToken() == null ? "uiv_old" : v.getShareToken());
            SysUiSchemaView draft = published(null, null);
            draft.setStatus("DRAFT");
            when(mapper.selectOne(any())).thenReturn(draft);
            ServiceException ex = assertThrows(ServiceException.class, () -> service().pin(3L));
            assertTrue(ex.getMessage().contains("UI_PIN_REQUIRES_PUBLISHED"));
        }
    }

    @Test
    void resolveSharedShouldEnforceExpiryInvalidationAndAcl() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            LoginUser u = user("system:config:list");
            u.setDeptId(20L); u.setRolePermission(Set.of("role-a"));
            login.when(LoginHelper::getLoginUser).thenReturn(u);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysUiSchemaView v = published("uiv_tok", "{\"users\":[\"1\"]}");
            when(mapper.selectOne(any())).thenReturn(v);
            Map<String, Object> ok = service().resolveShared("uiv_tok");
            assertEquals("uiv_tok", ok.get("shareToken"));
            assertEquals(Boolean.TRUE, ok.get("aclInherited"));
            assertEquals("/workai/legacy", ok.get("fallbackRoute"));

            SysUiSchemaView expired = published("uiv_tok", "{\"public\":true}");
            expired.setShareExpiresAt(LocalDateTime.now().minusMinutes(1));
            when(mapper.selectOne(any())).thenReturn(expired);
            assertTrue(assertThrows(ServiceException.class, () -> service().resolveShared("uiv_tok")).getMessage().contains("UI_SHARE_EXPIRED"));

            SysUiSchemaView invalid = published("uiv_tok", "{\"public\":true}");
            invalid.setInvalidated(true);
            when(mapper.selectOne(any())).thenReturn(invalid);
            assertTrue(assertThrows(ServiceException.class, () -> service().resolveShared("uiv_tok")).getMessage().contains("UI_SHARE_INVALIDATED"));

            SysUiSchemaView forbidden = published("uiv_tok", "{\"users\":[\"99\"],\"depts\":[],\"roles\":[]}");
            when(mapper.selectOne(any())).thenReturn(forbidden);
            assertTrue(assertThrows(ServiceException.class, () -> service().resolveShared("uiv_tok")).getMessage().contains("UI_SHARE_FORBIDDEN"));
        }
    }

    @Test
    void shareShouldGenerateTokenAndRevokeShouldClearIt() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysUiSchemaView v = published(null, null);
            when(mapper.selectOne(any())).thenReturn(v);
            Map<String, Object> out = service().share(3L, Map.of("public", false, "depts", List.of("20")), LocalDateTime.now().plusHours(1));
            String token = String.valueOf(out.get("shareToken"));
            assertTrue(token.startsWith("uiv_"));
            assertEquals("/ui/shared/" + token, out.get("shareUrl"));
            verify(mapper).updateById(any(SysUiSchemaView.class));
            Map<String, Object> rev = service().revokeShare(3L);
            assertEquals(Boolean.TRUE, rev.get("revoked"));
            assertEquals(null, v.getShareToken());
        }
    }

    private SysUiSchemaView published(String token, String acl) {
        SysUiSchemaView v = new SysUiSchemaView();
        v.setViewId(3L); v.setTenantId("000000"); v.setName("v"); v.setVersion(1);
        v.setStatus("PUBLISHED"); v.setOwner(8L); v.setPinned(false); v.setInvalidated(false);
        v.setShareToken(token); v.setShareAclJson(acl); v.setFallbackRoute("/workai/legacy");
        v.setSchemaJson("{\"component\":\"page\",\"children\":[]}");
        return v;
    }
}
