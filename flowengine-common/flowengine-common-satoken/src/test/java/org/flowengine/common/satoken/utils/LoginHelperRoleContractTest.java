package org.flowengine.common.satoken.utils;

import org.flowengine.common.core.constant.SystemConstants;
import org.flowengine.common.core.constant.TenantConstants;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * T1 安全契约：角色判定的边界语义。
 * <p>
 * isSuperAdmin / isTenantAdmin 是纯静态方法，但被鉴权过滤器、数据权限拦截器大量调用。
 * 一旦 null 被误判为管理员、或租户管理员角色键大小写失配，会造成越权。
 * 这里不启动 Spring 上下文、不依赖 DB/Redis，只钉死输入 → 输出的契约。
 */
@Tag("local")
class LoginHelperRoleContractTest {

    @Test
    void superAdmin_onlyExactIdOne() {
        assertTrue(LoginHelper.isSuperAdmin(SystemConstants.SUPER_ADMIN_ID));
        assertTrue(LoginHelper.isSuperAdmin(1L));
    }

    @Test
    void superAdmin_nullAndOtherIdsAreNotAdmin() {
        assertFalse(LoginHelper.isSuperAdmin(null));
        assertFalse(LoginHelper.isSuperAdmin(0L));
        assertFalse(LoginHelper.isSuperAdmin(2L));
        assertFalse(LoginHelper.isSuperAdmin(-1L));
    }

    @Test
    void tenantAdmin_nullAndEmptyAreFalse() {
        assertFalse(LoginHelper.isTenantAdmin((Set<String>) null));
        assertFalse(LoginHelper.isTenantAdmin(Collections.emptySet()));
    }

    @Test
    void tenantAdmin_exactRoleKeyOnly() {
        assertTrue(LoginHelper.isTenantAdmin(Set.of(TenantConstants.TENANT_ADMIN_ROLE_KEY)));
        Set<String> mixed = new LinkedHashSet<>();
        mixed.add("user");
        mixed.add(TenantConstants.TENANT_ADMIN_ROLE_KEY);
        assertTrue(LoginHelper.isTenantAdmin(mixed));
    }

    @Test
    void tenantAdmin_caseSensitive() {
        // 权限标识来自数据库，大小写敏感；"Admin" 不应获得租户管理员权限。
        assertFalse(LoginHelper.isTenantAdmin(Set.of("Admin")));
        assertFalse(LoginHelper.isTenantAdmin(Set.of("ADMIN")));
    }
}
