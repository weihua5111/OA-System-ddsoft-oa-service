package org.flowengine.oaproject.task.application.service.impl;

import org.flowengine.common.core.domain.dto.RoleDTO;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.domain.repository.CollabDataScopePort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 协同任务数据范围测试。
 *
 * <p>本域与 okr / crm / partner 不同：它不是另一种语义，而是**手工复刻了框架的
 * {@code DataScopeType}**——直接读 {@code role.getDataScope()} 的 1/2/3/4，
 * 还实现了「多角色取最宽」的优先级。既然复刻了同一套语义，就必须和框架保持一致，
 * 否则同一个角色在 system 模块和在这里会拿到不同的可见范围，而这种不一致没有任何提示。
 *
 * <p>重点钉三条：
 * ① 多角色并存的取宽顺序；② 无登录态/无角色必须落到 self 而不是 all；
 * ③ custom 分支要跨角色合并去重（漏合并等于少看数据，多算等于越权）。
 *
 * <p>另外记录一个易误读点：{@code scopeDeptIds} 返回空集合**不是「什么都看不到」**，
 * 调用方 {@code OaTaskServiceImpl} 把它当作「不追加部门 OR 条件」，
 * 用户仍能看到自己负责/创建/参与/抄送的任务。
 */
@Tag("dev")
class OaTaskPermScopeTest {

    private static final long ME = 7101L;
    private static final long MY_DEPT = 808L;

    private final CollabDataScopePort port = mock(CollabDataScopePort.class);
    private final OaTaskPermServiceImpl service = new OaTaskPermServiceImpl(port);

    private static RoleDTO role(Long id, String dataScope) {
        RoleDTO r = new RoleDTO();
        r.setRoleId(id);
        r.setDataScope(dataScope);
        return r;
    }

    private static LoginUser user(Long deptId, List<RoleDTO> roles) {
        LoginUser u = new LoginUser();
        u.setUserId(ME);
        u.setDeptId(deptId);
        u.setRoles(roles);
        return u;
    }

    private MockedStatic<LoginHelper> loginAs(LoginUser u, boolean superAdmin) {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(superAdmin);
        login.when(LoginHelper::getLoginUser).thenReturn(u);
        login.when(LoginHelper::getUserId).thenReturn(u == null ? null : ME);
        return login;
    }

    /** 无登录态：必须落到最窄的 self。返回 all 等于让匿名/定时任务链路看到全公司任务。 */
    @Test
    void 无登录态落到self而不是all() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenThrow(new IllegalStateException("no token"));
            login.when(LoginHelper::getLoginUser).thenThrow(new IllegalStateException("no token"));
            assertEquals("self", service.scopeOf(ME).dataScope());
            assertTrue(service.scopeDeptIds(ME).isEmpty());
        }
    }

    @Test
    void 有登录态但没有任何角色也落到self() {
        try (MockedStatic<LoginHelper> login = loginAs(user(MY_DEPT, List.of()), false)) {
            assertEquals("self", service.scopeOf(ME).dataScope());
            assertTrue(service.scopeDeptIds(ME).isEmpty(),
                    "无角色不应追加任何部门条件");
        }
    }

    /** 未知/异常的角色范围值必须走 self，不能被 default 分支当成放行。 */
    @Test
    void 非法dataScope按self处理() {
        try (MockedStatic<LoginHelper> login = loginAs(user(MY_DEPT, List.of(role(1L, "99"))), false)) {
            assertEquals("self", service.scopeOf(ME).dataScope());
            assertTrue(service.scopeDeptIds(ME).isEmpty());
        }
    }

    @Test
    void dataScope1即为全量可见() {
        try (MockedStatic<LoginHelper> login = loginAs(user(MY_DEPT, List.of(role(1L, "1"))), false)) {
            assertEquals("all", service.scopeOf(ME).dataScope());
        }
    }

    /**
     * 多角色取最宽：all > deptAndChild > dept > custom > self。
     * 这里断言「最宽者胜出」且只按胜出口径去查一次端口——
     * 若把每个角色都算一边再取并集，custom 会把不该看到的部门带进来。
     */
    @Test
    void 多角色并存时按最宽口径生效() {
        List<RoleDTO> roles = List.of(role(1L, "2"), role(2L, "3"), role(3L, "4"));
        when(port.selectDeptAndChildIds(MY_DEPT)).thenReturn(List.of(MY_DEPT, 809L));
        try (MockedStatic<LoginHelper> login = loginAs(user(MY_DEPT, roles), false)) {
            assertEquals(List.of(MY_DEPT, 809L), service.scopeDeptIds(ME));
            verify(port, never()).selectRoleCustomDeptIds(anyLong());
        }
    }

    @Test
    void 只有本部门范围时不查子部门() {
        try (MockedStatic<LoginHelper> login = loginAs(user(MY_DEPT, List.of(role(1L, "3"))), false)) {
            assertEquals(List.of(MY_DEPT), service.scopeDeptIds(ME));
            verify(port, never()).selectDeptAndChildIds(anyLong());
        }
    }

    /** custom 要跨角色合并并去重：漏合并少看数据，不去重会产生重复部门。 */
    @Test
    void 自定义范围跨角色合并且去重() {
        List<RoleDTO> roles = List.of(role(11L, "2"), role(12L, "2"));
        when(port.selectRoleCustomDeptIds(11L)).thenReturn(List.of(900L, 901L));
        when(port.selectRoleCustomDeptIds(12L)).thenReturn(List.of(901L, 902L));
        try (MockedStatic<LoginHelper> login = loginAs(user(MY_DEPT, roles), false)) {
            List<Long> ids = service.scopeDeptIds(ME);
            assertEquals(3, ids.size(), "三个不同部门，重复的 901 只应出现一次");
            assertFalse(ids.contains(999L));
            assertTrue(ids.containsAll(List.of(900L, 901L, 902L)));
        }
    }

    /** 归属部门缺失时不能退化成「按空部门查全量」，应不追加部门条件。 */
    @Test
    void 缺归属部门时部门类范围返回空而不是放开() {
        try (MockedStatic<LoginHelper> login = loginAs(user(null, List.of(role(1L, "4"))), false)) {
            assertTrue(service.scopeDeptIds(ME).isEmpty());
            verify(port, never()).selectDeptAndChildIds(anyLong());
        }
    }

    /** 超管走 SYSTEM 身份且不需要部门追加条件（调用方按 all 直接跳过收敛）。 */
    @Test
    void 超管不追加部门条件() {
        try (MockedStatic<LoginHelper> login = loginAs(user(MY_DEPT, List.of(role(1L, "3"))), true)) {
            assertTrue(service.scopeDeptIds(ME).isEmpty());
            assertEquals("SYSTEM", service.scopeOf(ME).role());
        }
    }
}
