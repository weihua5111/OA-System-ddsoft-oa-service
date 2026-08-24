package org.flowengine.common.core.constant;

/**
 * Multi-tenancy constants
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class TenantConstants {
    /** Default tenant ID */
    public static final String DEFAULT_TENANT_ID = "000000";
    /** Super admin role key */
    public static final String SUPER_ADMIN_ROLE_KEY = "SUPER_ADMIN";
    /** Tenant admin role key */
    public static final String TENANT_ADMIN_ROLE_KEY = "TENANT_ADMIN";
    /** Tenant admin role name */
    public static final String TENANT_ADMIN_ROLE_NAME = "租户管理员";
    /** Super admin ID for tenant context */
    public static final Long SUPER_ADMIN_ID = 1L;
}
