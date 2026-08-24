package org.dromara.common.satoken.utils;

import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.constant.TenantConstants;
import org.dromara.common.core.domain.model.LoginUser;
import org.dromara.common.redis.utils.RedisUtils;

import java.util.Set;

/**
 * 登录鉴权助手（ruoyi-common-mybatis 使用）
 * <p>
 * 委托给 ruoyi-common-satoken 的真实实现。
 * 注意：此类与 ruoyi-common-satoken 的 LoginHelper 共用同一份逻辑，
 * ruoyi-common-mybatis 通过反射/Spring 委托到真实实现。
 *
 * @author 陈伟华
 */
@Slf4j
public class LoginHelper {

    // ========== 兼容字段别名（与 satoken 版本一致）==========

    public static final String LOGIN_USER_KEY = "loginUser";
    public static final String TENANT_KEY = "tenantId";
    public static final String USER_KEY = "userId";
    public static final String USER_NAME_KEY = "userName";
    public static final String DEPT_KEY = "deptId";
    public static final String DEPT_NAME_KEY = "deptName";
    public static final String DEPT_CATEGORY_KEY = "deptCategory";
    public static final String CLIENT_KEY = "clientid";
    public static final String DEPT_ID_KEY = DEPT_KEY;
    // 20260609-新增：浏览器、操作系统、登录IP、登录地点、设备类型
    public static final String BROWSER_KEY = "browser";
    public static final String OS_KEY = "os";
    public static final String IPADDR_KEY = "ipaddr";
    public static final String LOGIN_LOCATION_KEY = "loginLocation";
    public static final String DEVICE_TYPE_KEY = "deviceType";

    // ========== 兼容旧字段别名 ==========

    public static final String NICK_NAME_KEY = "nickName";
    public static final String ROLE_IDS_KEY = "roleIds";
    public static final String CLIENT_ID_KEY = "clientId";
    private static final String SESSION_KEY_PREFIX = "satoken:session:";

    private LoginHelper() {
    }

    // ========== 委托方法（调用 satoken 版本的真实实现）==========

    /**
     * 获取当前登录用户数据库主键。优先读取 Token Extra；旧 Token 未携带 userId 时，
     * 从 sys_user:1 形式的登录标识中提取末段数字，保证两个兼容版 LoginHelper 行为一致。
     */
    public static Long getUserId() {
        Long userId = Convert.toLong(getExtra(USER_KEY));
        if (userId != null) {
            return userId;
        }
        try {
            String loginId = StpUtil.getLoginIdAsString();
            if (loginId == null || loginId.isBlank()) {
                return null;
            }
            int separatorIndex = loginId.lastIndexOf(':');
            return Convert.toLong(separatorIndex >= 0 ? loginId.substring(separatorIndex + 1) : loginId);
        } catch (Exception e) {
            return null;
        }
    }

    public static String getUsername() {
        return Convert.toStr(getExtra(USER_NAME_KEY));
    }

    public static String getNickName() {
        return Convert.toStr(getExtra(NICK_NAME_KEY));
    }

    public static Long getDeptId() {
        return Convert.toLong(getExtra(DEPT_KEY));
    }

    public static String getTenantId() {
        return Convert.toStr(getExtra(TENANT_KEY));
    }

    public static String getToken() {
        try {
            return StpUtil.getTokenValue();
        } catch (Exception e) {
            return null;
        }
    }

    public static String getIpaddr() {
        try {
            return cn.dev33.satoken.stp.StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return null;
        }
    }

    public static String getDeviceType() {
        try {
            return cn.dev33.satoken.stp.StpUtil.getLoginDevice();
        } catch (Exception e) {
            return null;
        }
    }

    public static java.util.List<Long> getRoleIds() {
        try {
            Object roleIds = getExtra(ROLE_IDS_KEY);
            if (roleIds == null) {
                return java.util.List.of();
            }
            if (roleIds instanceof java.util.List) {
                return (java.util.List<Long>) roleIds;
            }
            return java.util.List.of(Convert.toLong(roleIds));
        } catch (Exception e) {
            return java.util.List.of();
        }
    }

    public static boolean isAdmin() {
        Long userId = getUserId();
        return userId != null && userId == 1L;
    }

    public static boolean isSuperAdmin() {
        return isAdmin();
    }

    public static boolean isSuperAdmin(Long userId) {
        return userId != null && userId == 1L;
    }

    public static boolean isTenantAdmin() {
        LoginUser loginUser = getLoginUser();
        if (loginUser == null) {
            return false;
        }
        Set<String> perms = loginUser.getRolePermission();
        if (CollUtil.isEmpty(perms)) {
            return false;
        }
        return perms.contains(TenantConstants.TENANT_ADMIN_ROLE_KEY);
    }

    public static boolean isTenantAdmin(Set<String> rolePermission) {
        if (CollUtil.isEmpty(rolePermission)) {
            return false;
        }
        return rolePermission.contains(TenantConstants.TENANT_ADMIN_ROLE_KEY);
    }

    @SuppressWarnings("unchecked")
    public static LoginUser getLoginUser(String token) {
        if (token == null) {
            return null;
        }
        try {
            Object user = org.dromara.common.redis.utils.RedisUtils.getCacheObject(SESSION_KEY_PREFIX + token);
            if (user instanceof LoginUser lu) {
                return lu;
            }
        } catch (Exception e) {
            log.debug("[LoginHelper-mybatis] getLoginUser(token) 失败: {}", e.getMessage());
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public static LoginUser getLoginUser() {
        try {
            String token = StpUtil.getTokenValue();
            if (token != null) {
                Object user = org.dromara.common.redis.utils.RedisUtils.getCacheObject(SESSION_KEY_PREFIX + token);
                if (user instanceof LoginUser lu) {
                    return lu;
                }
            }
        } catch (Exception e) {
            log.debug("[LoginHelper-mybatis] getLoginUser() 失败: {}", e.getMessage());
        }
        return null;
    }

    public static boolean isLogin() {
        try {
            StpUtil.checkLogin();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static String getClientKey() {
        return Convert.toStr(getExtra(CLIENT_KEY));
    }

    public static String getClientId() {
        return Convert.toStr(getExtra(CLIENT_ID_KEY));
    }

    // 20260609-新增：获取浏览器类型
    public static String getBrowser() {
        return Convert.toStr(getExtra(BROWSER_KEY));
    }

    // 20260609-新增：获取操作系统
    public static String getOs() {
        return Convert.toStr(getExtra(OS_KEY));
    }

    // 20260609-新增：获取登录IP地址
    public static String getLoginIpaddr() {
        return Convert.toStr(getExtra(IPADDR_KEY));
    }

    // 20260609-新增：获取登录地点
    public static String getLoginLocation() {
        return Convert.toStr(getExtra(LOGIN_LOCATION_KEY));
    }

    // 20260609-新增：获取部门名称
    public static String getDeptName() {
        return Convert.toStr(getExtra(DEPT_NAME_KEY));
    }

    // 20260609-新增：获取部门类别编码
    public static String getDeptCategory() {
        return Convert.toStr(getExtra(DEPT_CATEGORY_KEY));
    }

    private static Object getExtra(String key) {
        try {
            return StpUtil.getExtra(key);
        } catch (Exception e) {
            return null;
        }
    }

    // ========== login 方法（直接调用 StpUtil，不调用自身，避免循环递归）==========

    public static void login(LoginUser loginUser, SaLoginParameter model) {
        login(loginUser.getLoginId(), loginUser, model);
    }

    public static void login(String loginId, LoginUser loginUser, SaLoginParameter model) {
        login((Object) loginId, loginUser, model);
    }

    public static void login(Object loginId, LoginUser loginUser, SaLoginParameter model) {
        model = ObjectUtil.defaultIfNull(model, new SaLoginParameter());
        StpUtil.login(loginId,
            model.setExtra(TENANT_KEY, loginUser.getTenantId())
                .setExtra(USER_KEY, loginUser.getUserId())
                .setExtra(USER_NAME_KEY, loginUser.getUsername())
                .setExtra(DEPT_KEY, loginUser.getDeptId())
                .setExtra(DEPT_NAME_KEY, loginUser.getDeptName())
                .setExtra(DEPT_CATEGORY_KEY, loginUser.getDeptCategory())
                // 20260609-新增：存储浏览器、操作系统、登录IP、登录地点、设备类型
                .setExtra(BROWSER_KEY, loginUser.getBrowser())
                .setExtra(OS_KEY, loginUser.getOs())
                .setExtra(IPADDR_KEY, loginUser.getIpaddr())
                .setExtra(LOGIN_LOCATION_KEY, loginUser.getLoginLocation())
                .setExtra(DEVICE_TYPE_KEY, loginUser.getDeviceType())
        );
        String token = StpUtil.getTokenValue();
        RedisUtils.setCacheObject(SESSION_KEY_PREFIX + token, loginUser);
    }
}
