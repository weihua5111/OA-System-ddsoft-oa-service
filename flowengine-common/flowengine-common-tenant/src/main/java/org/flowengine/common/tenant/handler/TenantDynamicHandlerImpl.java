package org.flowengine.common.tenant.handler;

import org.flowengine.common.tenant.helper.TenantHelper;
import org.springframework.stereotype.Component;

/**
 * TenantDynamicHandler 实现
 * <p>
 * 委托 TenantHelper.dynamic() 在租户上下文中执行任务。
 * 作为 Spring Bean 注册，供 satoken 模块的 UserActionListener 通过接口查找使用，
 * 避免 satoken 直接依赖 tenant 模块导致的循环依赖。
 *
 * @author 陈伟华
 */
@Component
public class TenantDynamicHandlerImpl implements TenantDynamicHandler {

    @Override
    public void dynamic(String tenantId, Runnable runnable) {
        TenantHelper.dynamic(tenantId, runnable);
    }

}
