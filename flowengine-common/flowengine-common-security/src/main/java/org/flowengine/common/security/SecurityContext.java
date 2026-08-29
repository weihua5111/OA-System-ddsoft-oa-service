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
     */
    public static String getTenantId() {
        return getTenantId();
    }
}
