package org.flowengine.common.tenant.helper;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

/**
 * 多租户隔离守卫：所有显式租户入口的统一 fail-closed 校验与拒绝审计。
 *
 * <p>规则：
 * <ul>
 *   <li>缺少租户上下文：拒绝，不再回落到 {@code 000000}；</li>
 *   <li>请求租户与当前上下文租户不一致：拒绝并记录结构化审计日志；</li>
 *   <li>无环境上下文（异步/系统线程）但显式传入非空租户：允许调用方绑定后继续。</li>
 * </ul>
 */
public final class TenantIsolationGuard {

    public static final String CODE_CROSS_TENANT = "TENANT_CROSS_DENIED";
    public static final String CODE_MISSING_TENANT = "TENANT_CONTEXT_MISSING";
    private static final Logger AUDIT = LoggerFactory.getLogger("TENANT_ACCESS_AUDIT");

    private TenantIsolationGuard() {
    }

    /** 要求当前上下文必须存在租户，否则拒绝。 */
    public static String requireTenantId() {
        String current = currentTenant();
        if (current == null || current.isBlank()) {
            deny(CODE_MISSING_TENANT, "current", "-", "tenant-context");
            throw new ServiceException("[" + CODE_MISSING_TENANT + "] 缺少租户上下文，已拒绝访问");
        }
        return current;
    }

    /** 要求当前上下文租户与目标资源租户严格一致。 */
    public static void requireSameTenant(String resourceTenantId, String resource) {
        String current = requireTenantId();
        if (resourceTenantId == null || resourceTenantId.isBlank() || !current.equals(resourceTenantId)) {
            deny(CODE_CROSS_TENANT, current, resourceTenantId, resource);
            throw new ServiceException("[" + CODE_CROSS_TENANT + "] 拒绝跨租户访问: " + resource);
        }
    }

    /**
     * 校验请求携带的显式租户：非空；若当前存在环境租户，必须与之一致。
     * 返回规范化后的请求租户，供后续绑定使用。
     */
    public static String requireTenantForRequest(String requestedTenantId, String resource) {
        if (requestedTenantId == null || requestedTenantId.isBlank()) {
            deny(CODE_MISSING_TENANT, currentTenant(), requestedTenantId, resource);
            throw new ServiceException("[" + CODE_MISSING_TENANT + "] 缺少租户上下文，已拒绝访问: " + resource);
        }
        String current = currentTenant();
        if (current != null && !current.isBlank() && !current.equals(requestedTenantId)) {
            deny(CODE_CROSS_TENANT, current, requestedTenantId, resource);
            throw new ServiceException("[" + CODE_CROSS_TENANT + "] 拒绝跨租户访问: " + resource);
        }
        return requestedTenantId;
    }

    /** 要求租户标识非空（用于没有当前登录上下文、但必须显式归属租户的写入）。 */
    public static String requireNonBlankTenant(String tenantId, String resource) {
        if (tenantId == null || tenantId.isBlank()) {
            deny(CODE_MISSING_TENANT, currentTenant(), tenantId, resource);
            throw new ServiceException("[" + CODE_MISSING_TENANT + "] 缺少租户上下文，已拒绝访问: " + resource);
        }
        return tenantId;
    }

    /** 仅用于审计读取，不抛异常。 */
    public static String currentTenant() {
        try {
            return TenantHelper.getTenantId();
        } catch (Exception | LinkageError ignore) {
            return null;
        }
    }

    private static void deny(String code, String current, String requested, String resource) {
        Long userId = null;
        try {
            userId = LoginHelper.getUserId();
        } catch (Exception | LinkageError ignore) {
            // 无登录上下文时保持为空
        }
        AUDIT.warn("[TENANT_ACCESS_DENIED] code={} resource={} currentTenant={} requestedTenant={} userId={} traceId={}",
                code, resource, safe(current), safe(requested), userId, safe(MDC.get("traceId")));
    }

    private static String safe(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}