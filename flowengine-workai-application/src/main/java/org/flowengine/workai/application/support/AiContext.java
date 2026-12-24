package org.flowengine.workai.application.support;

/** 调用方身份上下文：由接口层从 Sa-Token 构造，服务层不得再从线程上下文读取用户。 */
public record AiContext(String tenantId, Long userId, Long deptId, boolean admin, String ip) {

    public AiContext {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("[TENANT_CONTEXT_MISSING] AiContext 缺少 tenantId");
        }
        if (ip == null || ip.isBlank()) {
            ip = "-";
        }
    }

    public static AiContext system(String tenantId, Long userId, Long deptId) {
        return new AiContext(tenantId, userId, deptId, false, "automation");
    }
}
