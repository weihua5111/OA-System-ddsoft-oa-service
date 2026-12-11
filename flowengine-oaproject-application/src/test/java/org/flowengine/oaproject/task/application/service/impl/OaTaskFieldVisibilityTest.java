package org.flowengine.oaproject.task.application.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import org.flowengine.common.core.domain.dto.RoleDTO;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.domain.repository.CollabDataScopePort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * 敏感字段可见性测试（T2.2 决议B：与数据范围解耦）。
 *
 * <p>拆分前 {@code canViewField} 是 {@code "all".equals(resolveKind())}——
 * 数据范围为全部就能看成本。于是「跨部门协调员要看全公司任务但不该看成本」表达不了。
 * 拆分后两个维度独立，本测试逐条钉住这个独立性，尤其是**两个方向都要成立**：
 * 数据范围全量但无权限 → 看不到；数据范围窄但有权限 → 看得到。
 * 只测一个方向的话，实现退回「从数据范围推导」也照样能过。
 */
@Tag("dev")
class OaTaskFieldVisibilityTest {

    private static final long ME = 7201L;
    private static final long MY_DEPT = 810L;

    private final OaTaskPermServiceImpl service =
            new OaTaskPermServiceImpl(mock(CollabDataScopePort.class));

    private static RoleDTO role(String dataScope) {
        RoleDTO r = new RoleDTO();
        r.setRoleId(1L);
        r.setDataScope(dataScope);
        return r;
    }

    private static MockedStatic<LoginHelper> loginAs(String dataScope, boolean superAdmin) {
        LoginUser u = new LoginUser();
        u.setUserId(ME);
        u.setDeptId(MY_DEPT);
        u.setRoles(List.of(role(dataScope)));
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(superAdmin);
        login.when(LoginHelper::getLoginUser).thenReturn(u);
        login.when(LoginHelper::getUserId).thenReturn(ME);
        return login;
    }

    /** 非敏感字段任何人可见，不该被权限项牵连。 */
    @Test
    void 非敏感字段不受权限影响() {
        try (MockedStatic<LoginHelper> login = loginAs("5", false);
             MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(() -> StpUtil.hasPermission(OaTaskPermServiceImpl.SENSITIVE_FIELD_PERM)).thenReturn(false);
            assertTrue(service.canViewField(ME, "title"));
            assertTrue(service.canViewField(ME, "status"));
            assertTrue(service.canViewField(ME, null));
            assertTrue(service.canViewField(ME, "  "));
        }
    }

    /** 关键方向一：数据范围是全量，但没有敏感字段权限 → 仍然看不到。 */
    @Test
    void 数据范围全量但无权限时看不到敏感字段() {
        try (MockedStatic<LoginHelper> login = loginAs("1", false);
             MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(() -> StpUtil.hasPermission(OaTaskPermServiceImpl.SENSITIVE_FIELD_PERM)).thenReturn(false);
            assertFalse(service.canViewField(ME, "cost"), "拆开数据范围后，全量可见不再自动等于能看成本");
            assertFalse(service.canViewField(ME, "actualHours"));
            assertFalse(service.canViewField(ME, "project"));
        }
    }

    /** 关键方向二：数据范围只有本人，但有敏感字段权限 → 看得到（部门主管场景）。 */
    @Test
    void 数据范围窄但有权限时看得到敏感字段() {
        try (MockedStatic<LoginHelper> login = loginAs("5", false);
             MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(() -> StpUtil.hasPermission(OaTaskPermServiceImpl.SENSITIVE_FIELD_PERM)).thenReturn(true);
            assertTrue(service.canViewField(ME, "cost"));
            assertTrue(service.canViewField(ME, "actualHours"));
            assertTrue(service.canViewField(ME, "project"));
        }
    }

    @Test
    void 超管不受权限项限制() {
        try (MockedStatic<LoginHelper> login = loginAs("5", true);
             MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(() -> StpUtil.hasPermission(OaTaskPermServiceImpl.SENSITIVE_FIELD_PERM)).thenReturn(false);
            assertTrue(service.canViewField(ME, "cost"));
        }
    }

    /** 取不到登录态（定时任务/匿名链路）时按不可见处理，不能因为鉴权抛异常就放行。 */
    @Test
    void 无登录态时敏感字段不可见() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            login.when(LoginHelper::isSuperAdmin).thenThrow(new IllegalStateException("no token"));
            login.when(LoginHelper::getLoginUser).thenThrow(new IllegalStateException("no token"));
            stp.when(() -> StpUtil.hasPermission(OaTaskPermServiceImpl.SENSITIVE_FIELD_PERM))
                    .thenThrow(new IllegalStateException("no token"));
            assertFalse(service.canViewField(ME, "cost"));
            assertTrue(service.canViewField(ME, "title"), "非敏感字段不受影响");
        }
    }

    /** 监控与分享仍跟随数据范围——本次只拆字段，别顺手把这两处也改了。 */
    @Test
    void 角色分级仍由数据范围决定() {
        try (MockedStatic<LoginHelper> login = loginAs("1", false);
             MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(() -> StpUtil.hasPermission(OaTaskPermServiceImpl.SENSITIVE_FIELD_PERM)).thenReturn(false);
            assertTrue("LEADER".equals(service.roleOf(ME)),
                    "数据范围全量仍是 LEADER（监控/分享特权来源），与能否看成本无关");
        }
    }
}
