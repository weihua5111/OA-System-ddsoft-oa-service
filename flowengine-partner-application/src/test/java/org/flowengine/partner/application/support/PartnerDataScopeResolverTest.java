package org.flowengine.partner.application.support;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mockStatic;

/**
 * 伙伴域数据范围解析测试。
 *
 * <p>钉的是「什么情况下会放出全量数据」，而不是返回值好不好看。
 * 这类代码的失败方向是静默的：漏一次收敛，接口照常返回 200，
 * 只是多返回了别人的数据，不看数据库根本发现不了。
 *
 * <p>最重要的是<b>无登录态必须收敛到查不到东西</b>这一条：
 * 解析器用 -1 作为「库里不存在的 id」占位，若改成 0 或 null，
 * 语义就从「查不到」变成「不过滤」，定时任务与匿名链路会一次性拿到全量伙伴数据。
 */
@Tag("dev")
class PartnerDataScopeResolverTest {

    private static final long ME = 2001L;
    private static final long MY_DEPT = 300L;
    private static final long UNKNOWN_ID = -1L;

    private AtomicReference<Long> owner = new AtomicReference<>();
    private AtomicReference<Long> dept = new AtomicReference<>();

    /** 在已 mock 好登录态的作用域内执行一次解析。 */
    private void resolveAs(String scope) {
        owner.set(null);
        dept.set(null);
        PartnerDataScopeResolver.resolve(scope, owner::get, owner::set, dept::get, dept::set);
    }

    private static MockedStatic<LoginHelper> loginAs(Long userId, Long deptId) {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(userId);
        login.when(LoginHelper::getDeptId).thenReturn(deptId);
        return login;
    }

    /** 无登录上下文：LoginHelper 会抛异常，解析器必须落到「查不到」而不是「不过滤」。 */
    @Test
    void 无登录态必须收敛为空结果而不是放开全量() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenThrow(new IllegalStateException("no token"));
            login.when(LoginHelper::isSuperAdmin).thenThrow(new IllegalStateException("no token"));
            resolveAs(PartnerDataScopeResolver.SCOPE_MINE);
        }
        assertEquals(UNKNOWN_ID, owner.get(),
                "取不到登录人时必须写一个库里不存在的 id；null/0 等于不过滤，会放出全量数据");
    }

    @Test
    void 普通用户的我的视角只看到自己() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            resolveAs(PartnerDataScopeResolver.SCOPE_MINE);
        }
        assertEquals(ME, owner.get());
        assertNull(dept.get(), "「我的」不该额外叠部门条件，否则跨部门协作项会被误藏");
    }

    /** scope=all 是前端能传的值，非超管必须被降级，否则改个参数就越权。 */
    @Test
    void 非超管传all必须降级为我的() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            resolveAs(PartnerDataScopeResolver.SCOPE_ALL);
        }
        assertEquals(ME, owner.get(), "非超管的 all 要降级成 mine");
    }

    @Test
    void 超管传all才真的不设条件() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(LoginHelper::getDeptId).thenReturn(1L);
            resolveAs(PartnerDataScopeResolver.SCOPE_ALL);
        }
        assertNull(owner.get());
        assertNull(dept.get());
    }

    /**
     * 「全部 + 按部门筛」的语义是“该部门的全部”，不是“全部”。
     * 若口径把显式条件清掉，用户按某部门筛却拿到全公司数据。
     */
    @Test
    void 超管带显式部门条件时不被口径清掉() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            login.when(LoginHelper::getUserId).thenReturn(1L);
            login.when(LoginHelper::getDeptId).thenReturn(1L);
            owner.set(null);
            dept.set(MY_DEPT);
            PartnerDataScopeResolver.resolve(PartnerDataScopeResolver.SCOPE_ALL,
                    owner::get, owner::set, dept::get, dept::set);
        }
        assertEquals(MY_DEPT, dept.get());
    }

    @Test
    void 部门视角写入本部门且无部门时收敛为空() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            resolveAs(PartnerDataScopeResolver.SCOPE_DEPT);
        }
        assertEquals(MY_DEPT, dept.get());

        try (MockedStatic<LoginHelper> login = loginAs(ME, null)) {
            resolveAs(PartnerDataScopeResolver.SCOPE_DEPT);
        }
        assertEquals(UNKNOWN_ID, dept.get(), "取不到部门也不能退化成不过滤");
    }

    /** 空 scope 走最严的 mine，不能走 all。 */
    @Test
    void 空scope按最严口径处理() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            resolveAs(null);
        }
        assertEquals(ME, owner.get());
    }

    /** 前端传了没定义的值（拼错或被篡改），必须按最严处理而不是当成 all。 */
    @Test
    void 未知scope降级为我的() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            resolveAs("EVERYTHING");
        }
        assertEquals(ME, owner.get());
    }

    /** 调用方已经指定归属人时，口径不得覆盖——否则「查看某人详情」会被改写成查自己。 */
    @Test
    void 显式归属人不被口径改写() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            owner.set(9999L);
            dept.set(null);
            PartnerDataScopeResolver.resolve(PartnerDataScopeResolver.SCOPE_MINE,
                    owner::get, owner::set, dept::get, dept::set);
        }
        assertEquals(9999L, owner.get());
    }
}
