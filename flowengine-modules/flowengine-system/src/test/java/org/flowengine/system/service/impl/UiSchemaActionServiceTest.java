package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysUiSchemaView;
import org.flowengine.system.mapper.SysUiSchemaViewMapper;
import org.flowengine.system.service.PolicyKernelActionPort;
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

/** D1-13 声明式 UI 白名单、Action/Policy 决策、XSS 拦截、owner 校验、分享 ACL 收窄与失效。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class UiSchemaActionServiceTest {
    @Mock SysUiSchemaViewMapper mapper;
    @Mock PolicyKernelActionPort policyKernel;

    private UiSchemaActionService service() {
        UiSchemaActionService s = new UiSchemaActionService(mapper, new ObjectMapper());
        s.setPolicyKernel(policyKernel);
        return s;
    }

    private void allowPolicy() {
        when(policyKernel.decideRuntime(any())).thenReturn(Map.of("decision", "ALLOW", "reason", "policy matched"));
        when(policyKernel.rbacCheckRuntime(any(), any())).thenReturn(Map.of("allowed", true));
    }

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
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list", "system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            allowPolicy();
            UiSchemaActionService svc = service();
            List<String> errors = (List<String>) svc.validateSchema(Map.of(
                "component", "iframe", "src", "http://evil.example", "onclick", "x")).get("errors");
            assertTrue(errors.stream().anyMatch(s -> s.contains("not in whitelist")));
            assertTrue(errors.stream().anyMatch(s -> s.contains("forbidden")));
            assertTrue(errors.stream().anyMatch(s -> s.contains("dangerous content")));
            Map<String, Object> badAction = svc.validateSchema(Map.of("component", "page", "children", List.of(
                Map.of("component", "button", "text", "x", "action", "shell.exec"))));
            assertEquals(Boolean.FALSE, badAction.get("valid"));
            Map<String, Object> ok = svc.validateSchema(schema("正常文本"));
            assertEquals(Boolean.TRUE, ok.get("valid"));
        }
    }

    @Test
    void validateSchemaShouldDenyActionWhenPolicyDenies() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list", "system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(policyKernel.decideRuntime(any())).thenReturn(Map.of("decision", "DENY", "reason", "policy denied"));
            Map<String, Object> out = service().validateSchema(schema("正常文本"));
            assertEquals(Boolean.FALSE, out.get("valid"));
            List<String> errors = (List<String>) out.get("errors");
            assertTrue(errors.stream().anyMatch(s -> s.contains("denied by policy: agent.task.create")));
            assertEquals("policy-kernel", out.get("actionPolicySource"));
        }
    }

    @Test
    void validateSchemaShouldFailClosedWhenNoPolicyPortAvailable() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            UiSchemaActionService svc = new UiSchemaActionService(mapper, new ObjectMapper());
            Map<String, Object> out = svc.validateSchema(schema("正常文本"));
            assertEquals(Boolean.FALSE, out.get("valid"));
            List<String> errors = (List<String>) out.get("errors");
            assertTrue(errors.stream().anyMatch(s -> s.contains("action policy unavailable: agent.task.create")));
            assertEquals("unavailable", out.get("actionPolicySource"));
        }
    }

    @Test
    void updateShouldInvalidateOldShareAndPinShouldRequirePublished() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit", "system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            allowPolicy();
            SysUiSchemaView v = published("uiv_old", "{\"public\":true}");
            v.setOwner(1L);
            when(mapper.selectOne(any())).thenReturn(v);
            Map<String, Object> updated = service().update(3L, schema("新版本"), true);
            assertEquals(2, updated.get("version"));
            assertEquals(Boolean.TRUE, updated.get("invalidated"));
            assertEquals(null, updated.get("shareToken"));
            assertEquals(Boolean.FALSE, updated.get("versionHistoryPersisted"));
            assertEquals(Boolean.FALSE, updated.get("versionRollbackSupported"));
            assertEquals("uiv_old", v.getShareToken() == null ? "uiv_old" : v.getShareToken());
            SysUiSchemaView draft = published(null, null);
            draft.setStatus("DRAFT");
            draft.setOwner(1L);
            when(mapper.selectOne(any())).thenReturn(draft);
            ServiceException ex = assertThrows(ServiceException.class, () -> service().pin(3L));
            assertTrue(ex.getMessage().contains("UI_PIN_REQUIRES_PUBLISHED"));
        }
    }

    @Test
    void pinShareAndRevokeShouldRequireOwnerOrSuperAdmin() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit", "system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysUiSchemaView v = published("uiv_tok", "{\"public\":true}");
            v.setOwner(8L);
            when(mapper.selectOne(any())).thenReturn(v);
            assertTrue(assertThrows(ServiceException.class, () -> service().pin(3L)).getMessage().contains("UI_OWNER_REQUIRED"));
            assertTrue(assertThrows(ServiceException.class, () -> service().share(3L, Map.of("public", true), null)).getMessage().contains("UI_OWNER_REQUIRED"));
            assertTrue(assertThrows(ServiceException.class, () -> service().revokeShare(3L)).getMessage().contains("UI_OWNER_REQUIRED"));
        }
    }

    @Test
    void superAdminShouldOperateOthersView() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user());
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(true);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysUiSchemaView v = published(null, null);
            v.setOwner(8L);
            when(mapper.selectOne(any())).thenReturn(v);
            Map<String, Object> out = service().pin(3L);
            assertEquals(Boolean.TRUE, out.get("pinned"));
        }
    }

    @Test
    void resolveSharedShouldEnforceExpiryInvalidationAndAclWithTruthfulSource() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            LoginUser u = user("system:config:list");
            u.setDeptId(20L); u.setRolePermission(Set.of("role-a"));
            login.when(LoginHelper::getLoginUser).thenReturn(u);
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysUiSchemaView v = published("uiv_tok", "{\"users\":[\"1\"],\"_meta\":{\"inheritedFrom\":\"view:3:owner-scope\",\"narrowed\":false}}");
            when(mapper.selectOne(any())).thenReturn(v);
            Map<String, Object> ok = service().resolveShared("uiv_tok");
            assertEquals("uiv_tok", ok.get("shareToken"));
            assertEquals(Boolean.TRUE, ok.get("aclInherited"));
            assertEquals("view:3:owner-scope", ok.get("aclInheritedFrom"));
            assertEquals(Boolean.FALSE, ok.get("aclNarrowed"));
            assertEquals("/workai/legacy", ok.get("fallbackRoute"));

            SysUiSchemaView legacy = published("uiv_tok", "{\"users\":[\"1\"]}");
            when(mapper.selectOne(any())).thenReturn(legacy);
            Map<String, Object> legacyOut = service().resolveShared("uiv_tok");
            assertEquals(Boolean.FALSE, legacyOut.get("aclInherited"));
            assertEquals("legacy-unspecified", legacyOut.get("aclInheritedFrom"));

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
            v.setOwner(1L);
            when(mapper.selectOne(any())).thenReturn(v);
            Map<String, Object> out = service().share(3L, Map.of("public", false, "depts", List.of("20")), LocalDateTime.now().plusHours(1));
            String token = String.valueOf(out.get("shareToken"));
            assertTrue(token.startsWith("uiv_"));
            assertEquals("/ui/shared/" + token, out.get("shareUrl"));
            assertEquals("view:3:owner-scope", out.get("aclInheritedFrom"));
            assertEquals(Boolean.FALSE, out.get("aclNarrowed"));
            verify(mapper).updateById(any(SysUiSchemaView.class));
            Map<String, Object> rev = service().revokeShare(3L);
            assertEquals(Boolean.TRUE, rev.get("revoked"));
            assertEquals(null, v.getShareToken());
        }
    }

    @Test
    void reshareShouldIntersectWithPreviousAclAndNeverBroaden() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit", "system:config:list"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            SysUiSchemaView v = published(null, null);
            v.setOwner(1L);
            when(mapper.selectOne(any())).thenReturn(v);
            UiSchemaActionService svc = service();
            Map<String, Object> first = svc.share(3L, Map.of("users", List.of("1"), "roles", List.of("role-a")), LocalDateTime.now().plusHours(1));
            assertEquals("view:3:owner-scope", first.get("aclInheritedFrom"));
            assertEquals(Boolean.FALSE, first.get("aclNarrowed"));
            Map<String, Object> second = svc.share(3L, Map.of("public", true, "users", List.of("1", "2"), "roles", List.of("role-a")), LocalDateTime.now().plusHours(1));
            @SuppressWarnings("unchecked")
            Map<String, Object> acl = (Map<String, Object>) second.get("shareAcl");
            assertEquals(Boolean.FALSE, acl.get("public"));
            assertEquals(List.of("1"), acl.get("users"));
            assertEquals(List.of("role-a"), acl.get("roles"));
            assertEquals("view:3:previous-share-acl", second.get("aclInheritedFrom"));
            assertEquals(Boolean.TRUE, second.get("aclNarrowed"));
        }
    }

    @Test
    void generateShouldBeHonestNonStreamingAndIncludeCitationSlot() throws Exception {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:list", "system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            allowPolicy();
            Map<String, Object> out = service().generate("新建请假申请", "office");
            assertEquals(Boolean.FALSE, out.get("streaming"));
            assertEquals("template", out.get("renderMode"));
            assertTrue(String.valueOf(out.get("streamingNote")).contains("非真实流式"));
            @SuppressWarnings("unchecked")
            Map<String, Object> schema = (Map<String, Object>) out.get("schema");
            String json = new ObjectMapper().writeValueAsString(schema);
            assertTrue(json.contains("citationSource"));
            assertTrue(json.contains("knowledge.search"));
            @SuppressWarnings("unchecked")
            Map<String, Object> slot = (Map<String, Object>) out.get("citationSlot");
            assertEquals(Boolean.FALSE, slot.get("populated"));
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
