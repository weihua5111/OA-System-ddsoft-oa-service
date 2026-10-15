package org.flowengine.common.security;

import static org.flowengine.common.satoken.utils.LoginHelper.*;

/**
 * Security Context - 提供当前线程的安全上下文信息
 * 桥接至 org.flowengine.common.satoken.utils.LoginHelper
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class SecurityContext {

    private SecurityContext() {}

    /**
     * 获取当前登录用户ID
     */
    public static Long getCurrentUserId() {
        return getUserId();
    }

    /**
     * 获取当前登录用户ID，如果未登录返回 null
     */
    public static Long getCurrentUserIdOrNull() {
        try {
            return getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 获取当前登录用户名
     */
    public static String getCurrentUserName() {
        return getUsername();
    }

    /**
     * 获取当前登录用户名（兼容旧代码）
     */
    public static String getCurrentUsername() {
        return getUsername();
    }

    /**
     * 获取当前登录用户的租户ID
     *
     * <p><b>20261015-chenweihua 修复无限递归</b>：原实现写成 {@code return getTenantId();}，
     * 但本类自己就声明了 {@code getTenantId()}，类内成员优先于静态导入，
     * 于是这行代码调用的是自己 —— 一旦有人调用本方法即 {@code StackOverflowError}，
     * 且编译器不会报错、代码审查极易看漏（其余几个桥接方法没中招，
     * 仅仅因为本类没有同名声明 getUserId / getUsername）。</p>
     *
     * <p>这里改为显式写全 {@link org.flowengine.common.satoken.utils.LoginHelper} 类名，
     * 让「调用的是 LoginHelper 而不是自己」在代码上就是显然的，
     * 不再依赖「本类恰好没有同名方法」这一隐式前提。</p>
     */
    public static String getTenantId() {
        return org.flowengine.common.satoken.utils.LoginHelper.getTenantId();
    }
}
