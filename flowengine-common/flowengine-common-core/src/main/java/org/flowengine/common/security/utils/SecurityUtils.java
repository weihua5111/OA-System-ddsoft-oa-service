package org.flowengine.common.security.utils;

import cn.dev33.satoken.stp.StpUtil;

/**
 * 安全工具类
 *
 * @author 陈伟华
 */
public class SecurityUtils {

    private static final String KEY_USER_NAME = "userName";
    private static final String KEY_NICK_NAME = "nickName";
    private static final String KEY_DEPT_ID = "deptId";
    private static final String KEY_ROLE_IDS = "roleIds";
    private static final String KEY_TENANT_ID = "tenantId";
    /** LoginHelper.USER_KEY = "userId" */
    private static final String KEY_USER_ID = "userId";
    private static final Long ADMIN_USER_ID = 1L;

    /**
     * 获取当前登录用户ID
     * 注意：LoginHelper.login() 会把 userId 存到 token extra（key="userId"），
     * 而 StpUtil.getLoginIdAsLong() 解析的是 loginId（即 userType:userId 格式），
     * 后者会抛 NumberFormatException。优先从 extra 里拿。
     * <p>
     * 20260917-chenweihua：getExtra 在未挂上 JWT StpLogic 时会抛 ApiDisabledException，
     * 不能只 catch NumberFormatException，否则整条请求被 GlobalExceptionHandler 打成未知异常。
     * 与 LoginHelper.getExtra / getDeptId 一致：extra 失败则走 session / loginId 兜底。
     */
    public static Long getUserId() {
        if (!StpUtil.isLogin()) {
            return null;
        }
        try {
            // 优先从 token extra 读（与 LoginHelper.login 一致）；JWT 未就绪时吞掉异常继续兜底
            try {
                Object userId = StpUtil.getExtra(KEY_USER_ID);
                if (userId != null) {
                    return Long.valueOf(userId.toString());
                }
            } catch (Exception ignored) {
                // ApiDisabledException 等：未集成 jwt 或 StpLogic 未注入时 getExtra 不可用
            }
            // 兜底从 session 读（旧实现）
            try {
                Object sid = StpUtil.getSession().get(KEY_USER_ID);
                if (sid != null) {
                    return Long.valueOf(sid.toString());
                }
            } catch (Exception ignored) {
                // session 不可用时继续解析 loginId
            }
            // 最后兜底：手动解析 loginId（userType:userId），跳过冒号前面的部分
            Object loginId = StpUtil.getLoginId();
            if (loginId != null) {
                String s = loginId.toString();
                int idx = s.lastIndexOf(':');
                if (idx >= 0 && idx < s.length() - 1) {
                    return Long.valueOf(s.substring(idx + 1));
                }
                return Long.valueOf(s);
            }
            return null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 获取当前登录用户名
     */
    public static String getUsername() {
        if (!StpUtil.isLogin()) {
            return null;
        }
        Object username = StpUtil.getSession().get(KEY_USER_NAME);
        return username != null ? username.toString() : null;
    }

    /**
     * 获取当前登录用户部门ID
     */
    public static Long getDeptId() {
        if (!StpUtil.isLogin()) {
            return null;
        }
        try {
            Object deptId = StpUtil.getExtra(KEY_DEPT_ID);
            if (deptId != null) {
                return Long.valueOf(deptId.toString());
            }
        } catch (Exception ignored) {
        }
        Object deptId = StpUtil.getSession().get(KEY_DEPT_ID);
        return deptId != null ? Long.valueOf(deptId.toString()) : null;
    }

    /**
     * 获取当前登录用户信息
     */
    public static Object getLoginUser() {
        if (!StpUtil.isLogin()) {
            return null;
        }
        try {
            return StpUtil.getSession().get("loginUser");
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 判断是否已登录
     */
    public static boolean isLogin() {
        return StpUtil.isLogin();
    }

    /**
     * 判断是否为管理员
     */
    public static boolean isAdmin() {
        try {
            if (StpUtil.hasRole("admin")
                    || StpUtil.hasRole("superadmin")
                    || StpUtil.hasRole("超级管理员")) {
                return true;
            }
        } catch (Exception ignore) {
            // 未登录或角色组件未初始化
        }
        Long userId = getUserId();
        return userId != null && userId.equals(ADMIN_USER_ID);
    }

    /**
     * 获取登录ID
     */
    public static Object getLoginId() {
        if (!StpUtil.isLogin()) {
            return null;
        }
        return StpUtil.getLoginId();
    }
}
