package org.flowengine.common.satoken.utils;

import org.flowengine.common.core.domain.model.LoginUser;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * run-as 覆盖身份契约：作用域内所有身份读取方法返回申请人 LoginUser，退出（含异常/嵌套）恢复原值，
 * 且不触碰 Sa-Token / Redis 会话（无 Sa-Token 上下文时也不会抛异常）。
 */
@Tag("local")
class LoginHelperRunAsTest {

    private static LoginUser user(long userId, String tenantId, String username) {
        LoginUser u = new LoginUser();
        u.setUserId(userId);
        u.setTenantId(tenantId);
        u.setDeptId(userId * 10);
        u.setUsername(username);
        u.setNickname(username + "-nick");
        u.setDeptName("dept-" + userId);
        u.setDeptCategory("cat-" + userId);
        return u;
    }

    @Test
    void runAsOverridesIdentityAndRestoresOnExit() {
        LoginUser u = user(7L, "000000", "zhangsan");
        assertFalse(LoginHelper.isRunAs());

        LoginUser result = LoginHelper.runAs(u, () -> {
            assertTrue(LoginHelper.isRunAs());
            assertEquals(7L, LoginHelper.getUserId());
            assertEquals("7", LoginHelper.getUserIdStr());
            assertEquals("000000", LoginHelper.getTenantId());
            assertEquals(70L, LoginHelper.getDeptId());
            assertEquals("zhangsan", LoginHelper.getUsername());
            assertEquals("zhangsan-nick", LoginHelper.getNickName());
            assertEquals("dept-7", LoginHelper.getDeptName());
            assertEquals("cat-7", LoginHelper.getDeptCategory());
            LoginUser current = LoginHelper.getLoginUser();
            assertSame(u, current);
            return current;
        });
        assertSame(u, result);
        assertFalse(LoginHelper.isRunAs());

        // 嵌套：内层生效、退出内层恢复外层、退出外层恢复空
        LoginUser outer = user(8L, "000001", "lisi");
        LoginUser inner = user(9L, "000002", "wangwu");
        LoginHelper.runAs(outer, () -> {
            assertTrue(LoginHelper.isRunAs());
            assertEquals(8L, LoginHelper.getUserId());
            assertEquals("000001", LoginHelper.getTenantId());
            LoginHelper.runAs(inner, () -> {
                assertTrue(LoginHelper.isRunAs());
                assertEquals(9L, LoginHelper.getUserId());
                assertEquals("000002", LoginHelper.getTenantId());
                assertEquals("wangwu", LoginHelper.getUsername());
                return null;
            });
            assertTrue(LoginHelper.isRunAs());
            assertEquals(8L, LoginHelper.getUserId());
            assertEquals("000001", LoginHelper.getTenantId());
            return null;
        });
        assertFalse(LoginHelper.isRunAs());

        // work 抛异常时 finally 仍清除覆盖身份
        LoginUser boom = user(10L, "000003", "zhaoliu");
        assertThrows(IllegalStateException.class, () -> LoginHelper.runAs(boom, () -> {
            assertEquals(10L, LoginHelper.getUserId());
            assertEquals("000003", LoginHelper.getTenantId());
            throw new IllegalStateException("boom");
        }));
        assertFalse(LoginHelper.isRunAs());
    }
}
