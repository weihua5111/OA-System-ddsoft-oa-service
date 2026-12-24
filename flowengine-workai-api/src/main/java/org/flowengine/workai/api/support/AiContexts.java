package org.flowengine.workai.api.support;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.workai.application.support.AiContext;

/** 接口层登录态 → 应用上下文（应用/领域层不感知 Sa-Token）。 */
public final class AiContexts {

    private AiContexts() {
    }

    public static AiContext current() {
        Long userId = LoginHelper.getUserId();
        return new AiContext(LoginHelper.getTenantId(), userId, LoginHelper.getDeptId(), isAdmin(userId),
                LoginHelper.getIpaddr());
    }

    public static boolean isLoggedIn() {
        try {
            return LoginHelper.isLogin();
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isAdmin(Long userId) {
        if (userId != null && userId == 1L) {
            return true;
        }
        try {
            return LoginHelper.isSuperAdmin() || LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
        } catch (Exception e) {
            return false;
        }
    }
}