package org.flowengine.common.tenant.handler;

/**
 * 租户动态执行器接口
 * <p>
 * 用于在指定租户上下文中执行代码，解耦 satoken 与 tenant 模块的循环依赖。
 * satoken 的 UserActionListener 通过 Spring 查找此接口的实现（由 tenant 模块提供），
 * 无需直接依赖 tenant 模块。
 * <p>
 * 定义在 core 模块中，satoken 和 tenant 都依赖 core，因此均可访问此接口。
 *
 * @author 陈伟华
 */
@FunctionalInterface
public interface TenantDynamicHandler {

    /**
     * 在指定动态租户上下文中执行任务
     *
     * @param tenantId 租户ID
     * @param runnable 要执行的任务
     */
    void dynamic(String tenantId, Runnable runnable);

}
