package org.flowengine.audit.application.ai;

/**
 * 审计 AI 工具执行所需的身份解析端口：在不依赖 Sa-Token 当前请求上下文的执行线程中，
 * 按能力上下文里携带的用户 ID 解析菜单权限与用户名（例如嵌入令牌调用、审批代执行）。
 */
public interface AuditAiIdentityResolver {

    /** 用户是否拥有指定菜单权限（超级管理员由调用方提前放行）。 */
    boolean hasPermission(Long userId, String permission);

    /** 解析用户账号名；解析失败返回 null。 */
    String username(Long userId);
}