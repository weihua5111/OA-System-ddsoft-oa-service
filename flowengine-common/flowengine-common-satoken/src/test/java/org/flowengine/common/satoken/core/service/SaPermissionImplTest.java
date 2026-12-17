package org.flowengine.common.satoken.core.service;

import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.enums.UserType;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.service.PermissionService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * SaPermissionImpl 行为锁定（20261214 容量治理配套）。
 *
 * <p>去反射改造只换「怎么读 LoginUser 的四个 getter」，不改「读不到时怎么办」。
 * 这里钉死四种分支，尤其是残缺会话必须回源数据库（不能因为改造静默返回空权限导致 403），
 * 以及 loginId 不匹配时必须以服务端数据为准（防止会话串号提权）。
 *
 * <p>不启动 Spring 上下文：LoginHelper 用 mockStatic 隔离；PermissionService 用 spy 覆写
 * protected 的 getPermissionService() 注入，避免对 final 工具类 SpringUtils 做静态 mock。
 */
@Tag("local")
class SaPermissionImplTest {

    private MockedStatic<LoginHelper> loginHelperMock;

    @AfterEach
    void tearDown() {
        if (loginHelperMock != null) {
            loginHelperMock.close();
            loginHelperMock = null;
        }
    }

    /** 完整会话：直接读会话里的权限集合，不回源数据库 */
    @Test
    void fullSession_returnsSessionPermissions_withoutDbFallback() {
        LoginUser user = loginUser("sys_user:1001", Set.of("sys:user:list", "workflow:todo:list"),
                Set.of("admin"));
        mockSession(user);
        PermissionService ps = permissionService(Set.of("db:perm"), Set.of("db:role"));
        SaPermissionImpl impl = implWith(ps);

        assertSameElements(List.of("sys:user:list", "workflow:todo:list"), impl.getPermissionList("sys_user:1001", "login"));
        assertSameElements(List.of("admin"), impl.getRoleList("sys_user:1001", "login"));

        verify(ps, never()).getMenuPermission(any());
        verify(ps, never()).getRolePermission(any());
    }

    /** 残缺会话：menuPermission / rolePermission 为空时必须回源数据库，不能返回空列表 */
    @Test
    void incompleteSession_fallsBackToDb() {
        LoginUser user = loginUser("sys_user:1002", Set.of(), Set.of());
        mockSession(user);
        PermissionService ps = permissionService(Set.of("sys:user:list"), Set.of("role_a", "role_b"));
        SaPermissionImpl impl = implWith(ps);

        assertSameElements(List.of("sys:user:list"), impl.getPermissionList("sys_user:1002", "login"));
        assertSameElements(List.of("role_a", "role_b"), impl.getRoleList("sys_user:1002", "login"));
        verify(ps).getMenuPermission(1002L);
        verify(ps).getRolePermission(1002L);
    }

    /** 会话 loginId 与入参不一致：按服务端数据为准，防止串号提权 */
    @Test
    void mismatchedLoginId_fallsBackToDb() {
        LoginUser user = loginUser("sys_user:9999", Set.of("all:permission"), Set.of("superadmin"));
        mockSession(user);
        PermissionService ps = permissionService(Set.of("limited:list"), Set.of("normal"));
        SaPermissionImpl impl = implWith(ps);

        assertSameElements(List.of("limited:list"), impl.getPermissionList("sys_user:1003", "login"));
        assertSameElements(List.of("normal"), impl.getRoleList("sys_user:1003", "login"));
    }

    /** 会话缺失（Redis 取不到）：回源数据库 */
    @Test
    void missingSession_fallsBackToDb() {
        mockSession(null);
        PermissionService ps = permissionService(Set.of("fallback:perm"), Set.of("fallback:role"));
        SaPermissionImpl impl = implWith(ps);

        assertSameElements(List.of("fallback:perm"), impl.getPermissionList("sys_user:1004", "login"));
        assertSameElements(List.of("fallback:role"), impl.getRoleList("sys_user:1004", "login"));
    }

    /** PermissionService 缺失时保持既有失败取向：抛 ServiceException，不是静默返回空权限 */
    @Test
    void missingPermissionService_throws() {
        mockSession(null);
        SaPermissionImpl impl = implWith(null);

        assertThrows(ServiceException.class, () -> impl.getPermissionList("sys_user:1005", "login"));
        assertThrows(ServiceException.class, () -> impl.getRoleList("sys_user:1005", "login"));
    }

    /** loginId 格式非法仍然抛 ServiceException（parseUserId 的既有契约） */
    @Test
    void malformedLoginId_throws() {
        mockSession(null);
        PermissionService ps = permissionService(Set.of(), Set.of());
        SaPermissionImpl impl = implWith(ps);

        assertThrows(ServiceException.class,
                () -> impl.getPermissionList("not-a-login-id", "login"));
        verify(ps, never()).getMenuPermission(any());
    }

    /** 权限/角色是 Set 迭代产出，顺序不保证；按元素集合断言，避免偶发失败。 */
    private static void assertSameElements(List<String> expected, List<String> actual) {
        assertEquals(Set.copyOf(expected), Set.copyOf(actual));
    }

    private void mockSession(LoginUser user) {
        loginHelperMock = mockStatic(LoginHelper.class);
        loginHelperMock.when(LoginHelper::getLoginUser).thenReturn(user);
    }

    private SaPermissionImpl implWith(PermissionService ps) {
        SaPermissionImpl impl = spy(new SaPermissionImpl());
        doReturn(ps).when(impl).getPermissionService();
        return impl;
    }

    /** loginId 是计算属性：userType + ":" + userId（见 LoginUser#getLoginId）。 */
    private LoginUser loginUser(String loginId, Set<String> menus, Set<String> roles) {
        LoginUser user = new LoginUser();
        user.setUserType(UserType.SYS_USER.getUserType());
        user.setUserId(Long.valueOf(loginId.substring(loginId.lastIndexOf(':') + 1)));
        user.setMenuPermission(menus);
        user.setRolePermission(roles);
        return user;
    }

    private PermissionService permissionService(Set<String> menus, Set<String> roles) {
        PermissionService ps = mock(PermissionService.class);
        when(ps.getMenuPermission(any())).thenReturn(menus);
        when(ps.getRolePermission(any())).thenReturn(roles);
        return ps;
    }
}
