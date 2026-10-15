package org.flowengine.common.security;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;

/**
 * {@link SecurityContext} 静态桥接方法的防回归测试。
 *
 * <p><b>20261015-chenweihua</b>：{@code getTenantId()} 曾写成 {@code return getTenantId();}。
 * 本类自己声明了同名方法，类内成员优先于 {@code import static LoginHelper.*}，
 * 于是该行调用的是自己 —— 任何一次调用都会 {@code StackOverflowError}。
 * 编译器不报错、单测也没有覆盖，属于「写对也不会被验证、写错也不会被发现」的位置。</p>
 *
 * <p>本测试的价值不在于断言业务返回值，而在于<b>让无限递归一定会炸出来</b>：
 * 一旦有人把实现改回自调用，这里直接抛 {@code StackOverflowError} 使用例失败。
 * 用静态 mock 而不是真实登录上下文，是为了让断言与 Sa-Token / Redis 基础设施完全解耦。</p>
 */
@Tag("dev")
@DisplayName("SecurityContext 静态桥接")
class SecurityContextTest {

    @Test
    @DisplayName("getTenantId 真正委派给 LoginHelper，而不是自调用")
    void getTenantId_should_delegate_to_loginHelper() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getTenantId).thenReturn("tenant-7");

            assertThat(SecurityContext.getTenantId()).isEqualTo("tenant-7");
        }
    }

    @Test
    @DisplayName("LoginHelper 返回 null 时如实透传 null，不自行兜底成默认值")
    void getTenantId_should_pass_through_null() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getTenantId).thenReturn(null);

            assertThat(SecurityContext.getTenantId()).isNull();
        }
    }

    @Test
    @DisplayName("其余桥接方法同样委派 LoginHelper")
    void other_bridges_should_delegate_to_loginHelper() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(42L);
            login.when(LoginHelper::getUsername).thenReturn("alice");

            assertThat(SecurityContext.getCurrentUserId()).isEqualTo(42L);
            assertThat(SecurityContext.getCurrentUserIdOrNull()).isEqualTo(42L);
            assertThat(SecurityContext.getCurrentUserName()).isEqualTo("alice");
            assertThat(SecurityContext.getCurrentUsername()).isEqualTo("alice");
        }
    }
}
