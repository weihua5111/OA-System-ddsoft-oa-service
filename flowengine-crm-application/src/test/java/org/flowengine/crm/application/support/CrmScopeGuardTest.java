package org.flowengine.crm.application.support;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mockStatic;

/**
 * 20261106-chenweihua（审计 B1）：单条操作数据范围守卫的口径测试。
 *
 * <p>意图：列表按数据范围收敛了，{@code selectById} 这一层却什么条件都不带 ——
 * 知道别人的单据 id 就能读能改（CWE-639 水平越权）。守卫把「列表可见」与
 * 「单条可操作」钉成同一个口径，所以这里逐条钉住六种放行/拒绝路径：
 * 超管、公海、归属人、同部门、协作人、以及最危险的两类 ——
 * 「别人的私有数据」必须 403、「没有登录态」必须 403 而不是 500。
 *
 * <p>为什么用纯本地实体：{@code assertScope} 只依赖传入的 getter，
 * 用 CRM 实体反而会把测试绑到表结构上；一个内部类就够表达全部判定输入。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class CrmScopeGuardTest {

    private static final Long ME = 7001L;
    private static final Long OTHER = 8002L;
    private static final Long MY_DEPT = 3001L;
    private static final Long OTHER_DEPT = 3099L;

    /** 被测守卫的最小输入体（等价于 CRM 实体的归属四列） */
    private static final class Row {
        private final Long id;
        private final Long ownerId;
        private final Long deptId;
        private final String isPublic;
        private final String team;

        Row(Long ownerId, Long deptId, String isPublic, String team) {
            this.id = 5001L;
            this.ownerId = ownerId;
            this.deptId = deptId;
            this.isPublic = isPublic;
            this.team = team;
        }

        Long getId() {
            return id;
        }

        Long getOwnerId() {
            return ownerId;
        }

        Long getDeptId() {
            return deptId;
        }

        String getIsPublic() {
            return isPublic;
        }

        String getTeam() {
            return team;
        }
    }

    private static void guard(Row row) {
        CrmScopeGuard.assertScope(row, "回款单",
                Row::getId, Row::getOwnerId, Row::getDeptId, Row::getIsPublic, Row::getTeam);
    }

    /** 无公海/协作人语义的资源（财务单据）：两个 getter 传 null 也要能判定 */
    private static void guardOwnerOnly(Row row) {
        CrmScopeGuard.assertScope(row, "发票", Row::getId, Row::getOwnerId, Row::getDeptId, null, null);
    }

    private static MockedStatic<LoginHelper> loginAs(Long userId, Long deptId) {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
        login.when(LoginHelper::isSuperAdmin).thenReturn(false);
        login.when(LoginHelper::getUserId).thenReturn(userId);
        login.when(LoginHelper::getDeptId).thenReturn(deptId);
        return login;
    }

    @Test
    void 超管放行_不必是自己的数据() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(true);
            assertDoesNotThrow(() -> guard(new Row(OTHER, OTHER_DEPT, null, null)));
        }
    }

    @Test
    void 公海资源对所有人放行_归属位不作数() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenReturn(false);
            assertDoesNotThrow(() -> guard(new Row(OTHER, OTHER_DEPT, "1", null)));
        }
    }

    @Test
    void 归属是自己_放行() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertDoesNotThrow(() -> guard(new Row(ME, OTHER_DEPT, null, null)));
        }
    }

    @Test
    void 同部门_放行() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertDoesNotThrow(() -> guard(new Row(OTHER, MY_DEPT, null, null)));
        }
    }

    @Test
    void 协作人_放行_数字与字符串两种写法都认() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            assertDoesNotThrow(() -> guard(new Row(OTHER, OTHER_DEPT, null,
                    "[{\"userId\":" + ME + ",\"name\":\"张三\"}]")));
            assertDoesNotThrow(() -> guard(new Row(OTHER, OTHER_DEPT, null,
                    "[{\"id\":\"" + ME + "\"}]")));
        }
    }

    @Test
    void 协作人列是脏数据_不抛异常_按无权处理() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> guard(new Row(OTHER, OTHER_DEPT, null, "not-a-json")));
            assertEquals(403, ex.getCode());
        }
    }

    @Test
    void 别人的私有数据_拒绝403() {
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> guard(new Row(OTHER, OTHER_DEPT, null, null)));
            assertEquals(403, ex.getCode());
            assertEquals("没有权限操作该回款单", ex.getMessage());
        }
    }

    @Test
    void 没有登录态_拒绝而不是空指针() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            // 未 stub：静态 mock 返回类型默认值（false / null），等价于「取不到身份」
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> guardOwnerOnly(new Row(OTHER, OTHER_DEPT, null, null)));
            assertEquals(403, ex.getCode());
        }
    }

    @Test
    void 取不到身份时LoginHelper抛异常_也是拒绝而不是500() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::isSuperAdmin).thenThrow(new IllegalStateException("无 web 上下文"));
            login.when(LoginHelper::getUserId).thenThrow(new IllegalStateException("无 web 上下文"));
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> guardOwnerOnly(new Row(OTHER, OTHER_DEPT, null, null)));
            assertEquals(403, ex.getCode());
        }
    }

    @Test
    void 实体为null_报不存在_与越权区分开() {
        ServiceException ex = assertThrows(ServiceException.class, () -> guard(null));
        assertEquals("回款单不存在或已删除", ex.getMessage());
    }

    @Test
    void 异步导出线程_用捕获的发起人身份判定_不再读登录态() {
        CrmLoginContext context;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            context = CrmLoginContext.capture();
        }
        // 静态 mock 已关闭：此刻真实 LoginHelper 没有 web 上下文，
        // 只有上下文里携带的身份能用 —— 这正是导出任务「文件是空的」那条链路的修法。
        assertDoesNotThrow(() -> context.runWith(() -> guard(new Row(ME, OTHER_DEPT, null, null))));
        assertThrows(ServiceException.class,
                () -> context.runWith(() -> guard(new Row(OTHER, OTHER_DEPT, null, null))));
    }

    @Test
    void 上下文用完后还原_线程复用不会顶替上一个任务的身份() {
        CrmLoginContext context;
        try (MockedStatic<LoginHelper> login = loginAs(ME, MY_DEPT)) {
            context = CrmLoginContext.capture();
        }
        context.runWith(() -> assertEquals(context, CrmLoginContext.current()));
        assertNull(CrmLoginContext.current());
    }
}
