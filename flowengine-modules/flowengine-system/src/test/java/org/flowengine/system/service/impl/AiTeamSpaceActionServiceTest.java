package org.flowengine.system.service.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysAiTeamMember;
import org.flowengine.system.domain.SysAiTeamSpace;
import org.flowengine.system.domain.SysAiTemplate;
import org.flowengine.system.domain.SysAiTemplateShare;
import org.flowengine.system.mapper.SysAiTeamMemberMapper;
import org.flowengine.system.mapper.SysAiTeamSpaceMapper;
import org.flowengine.system.mapper.SysAiTemplateMapper;
import org.flowengine.system.mapper.SysAiTemplateShareMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** 团队空间与模板分享协作：空间创建、角色权限、注入拦截、分享令牌与复制授权。 */
@Tag("dev")
@Tag("local")
class AiTeamSpaceActionServiceTest {

    private static final String TENANT = "000000";

    private final SysAiTeamSpaceMapper spaceMapper = mock(SysAiTeamSpaceMapper.class);
    private final SysAiTeamMemberMapper memberMapper = mock(SysAiTeamMemberMapper.class);
    private final SysAiTemplateMapper templateMapper = mock(SysAiTemplateMapper.class);
    private final SysAiTemplateShareMapper shareMapper = mock(SysAiTemplateShareMapper.class);
    private final AiTeamSpaceActionService service = new AiTeamSpaceActionService(
            spaceMapper, memberMapper, templateMapper, shareMapper);

    private static LoginUser user(long userId, String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(userId);
        u.setTenantId(TENANT);
        u.setMenuPermission(Set.of(perms));
        return u;
    }

    private static SysAiTeamSpace space(long id, long owner) {
        SysAiTeamSpace s = new SysAiTeamSpace();
        s.setSpaceId(id);
        s.setTenantId(TENANT);
        s.setCode("TEAM_A");
        s.setName("研发团队");
        s.setOwner(owner);
        s.setVisibility("TEAM");
        s.setCreatedAt(LocalDateTime.now());
        s.setUpdatedAt(LocalDateTime.now());
        return s;
    }

    private static SysAiTeamMember member(long spaceId, long userId, String role) {
        SysAiTeamMember m = new SysAiTeamMember();
        m.setSpaceId(spaceId);
        m.setTenantId(TENANT);
        m.setUserId(userId);
        m.setRole(role);
        return m;
    }

    private static SysAiTemplate template(long id, long spaceId, String status, String content) {
        SysAiTemplate t = new SysAiTemplate();
        t.setTemplateId(id);
        t.setTenantId(TENANT);
        t.setSpaceId(spaceId);
        t.setCode("TPL_A");
        t.setName("知识库问答模板");
        t.setCategory("AGENT");
        t.setContentJson(content);
        t.setVersion(1);
        t.setStatus(status);
        t.setShareEnabled(false);
        t.setCreatedBy(1L);
        return t;
    }

    @Test
    void 创建空间自动写入创建者角色且拒绝重复标识() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user(1L, "system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
            when(spaceMapper.selectOne(any())).thenReturn(null);
            AtomicLong seq = new AtomicLong(100L);
            doAnswer(inv -> {
                SysAiTeamSpace s = inv.getArgument(0);
                s.setSpaceId(seq.incrementAndGet());
                return 1;
            }).when(spaceMapper).insert(any(SysAiTeamSpace.class));

            Map<String, Object> out = service.createSpace(Map.of("code", "team_a", "name", "研发团队"));
            assertEquals(101L, out.get("spaceId"));
            assertEquals("TEAM_A", out.get("code"));
            assertEquals(1L, out.get("owner"));

            ArgumentCaptor<SysAiTeamMember> captor = ArgumentCaptor.forClass(SysAiTeamMember.class);
            org.mockito.Mockito.verify(memberMapper).insert(captor.capture());
            assertEquals("OWNER", captor.getValue().getRole());
            assertEquals(1L, captor.getValue().getUserId());

            when(spaceMapper.selectOne(any())).thenReturn(space(101L, 1L));
            assertThrows(ServiceException.class,
                    () -> service.createSpace(Map.of("code", "team_a", "name", "重复")));
        }
    }

    @Test
    void 无空间角色时拒绝编辑模板() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user(2L, "system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(2L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
            when(spaceMapper.selectById(1L)).thenReturn(space(1L, 1L));
            when(memberMapper.selectOne(any())).thenReturn(null);
            when(templateMapper.selectById(10L)).thenReturn(template(10L, 1L, "DRAFT", "{}"));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.updateTemplate(10L, Map.of("name", "越权修改")));
            assertTrue(ex.getMessage().contains("AI_TEAM_FORBIDDEN"));
        }
    }

    @Test
    void 模板内容包含脚本载荷时被拒绝() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user(1L, "system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
            when(spaceMapper.selectById(1L)).thenReturn(space(1L, 1L));
            when(memberMapper.selectOne(any())).thenReturn(member(1L, 1L, "OWNER"));
            when(templateMapper.selectCount(any())).thenReturn(0L);

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.createTemplate(1L, Map.of("code", "bad", "name", "恶意模板",
                            "content", Map.of("html", "<script>alert(1)</script>"))));
            assertTrue(ex.getMessage().contains("AI_TEAM_024"));
        }
    }

    @Test
    void 发布后可生成分享令牌并凭令牌读取且VIEW权限不可复制() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user(1L, "system:config:list", "system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
            when(spaceMapper.selectById(1L)).thenReturn(space(1L, 1L));
            when(memberMapper.selectOne(any())).thenReturn(member(1L, 1L, "OWNER"));
            when(shareMapper.selectList(any())).thenReturn(List.of());
            SysAiTemplate t = template(10L, 1L, "PUBLISHED", "{\"component\":\"page\"}");
            when(templateMapper.selectById(10L)).thenReturn(t);

            Map<String, Object> shared = service.shareTemplate(10L, Map.of("permission", "VIEW"));
            String token = String.valueOf(shared.get("shareToken"));
            assertTrue(token.startsWith("tpl_"));
            assertEquals(Boolean.TRUE, shared.get("shareEnabled"));

            ArgumentCaptor<SysAiTemplateShare> shareCaptor = ArgumentCaptor.forClass(SysAiTemplateShare.class);
            org.mockito.Mockito.verify(shareMapper).insert(shareCaptor.capture());
            assertEquals("VIEW", shareCaptor.getValue().getPermission());
            assertEquals(token, shareCaptor.getValue().getToken());

            when(shareMapper.selectOne(any())).thenReturn(shareCaptor.getValue());
            t.setShareToken(token);
            t.setShareEnabled(true);
            Map<String, Object> resolved = service.resolveShared(token);
            assertEquals("VIEW", resolved.get("permission"));
            assertNotNull(resolved.get("content"));

            ServiceException denied = assertThrows(ServiceException.class,
                    () -> service.copyToSpace(token, 1L));
            assertTrue(denied.getMessage().contains("AI_TEAM_015"));
        }
    }

    @Test
    void 撤销分享后令牌立即失效() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user(1L, "system:config:list", "system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn(TENANT);
            SysAiTemplateShare revoked = new SysAiTemplateShare();
            revoked.setTenantId(TENANT);
            revoked.setToken("tpl_revoked");
            revoked.setRevokedAt(LocalDateTime.now());
            when(shareMapper.selectOne(any())).thenReturn(revoked);

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service.resolveShared("tpl_revoked"));
            assertTrue(ex.getMessage().contains("AI_TEAM_014"));
        }
    }
}
