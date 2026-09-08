package org.flowengine.common.tenant.manager;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.plugins.InterceptorIgnoreHelper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.constant.GlobalConstants;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.redis.manager.PlusSpringCacheManager;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.springframework.cache.Cache;

/**
 * 重写 cacheName 处理方法 支持多租户
 *
 * @author 陈伟华
 */
@Slf4j
public class TenantSpringCacheManager extends PlusSpringCacheManager {

    public TenantSpringCacheManager() {
        super();
    }

    @Override
    public Cache getCache(String name) {
        if (InterceptorIgnoreHelper.willIgnoreTenantLine("")) {
            return super.getCache(name);
        }
        if (StringUtils.contains(name, GlobalConstants.GLOBAL_REDIS_KEY)) {
            return super.getCache(name);
        }
        String tenantId = TenantHelper.getTenantId();
        if (StringUtils.isBlank(tenantId)) {
            // 20260908-陈伟华-租户ID为空时，记录详细信息帮助诊断
            log.error("无法获取有效的租户id -> Null, cacheName={}, loginStatus={}, loginId={}",
                name,
                LoginHelper.isLogin(),
                LoginHelper.isLogin() ? StpUtil.getLoginIdAsString() : "未登录");
            
            // 20260908-陈伟华-修复：登录状态下尝试从SaToken extra直接获取租户ID作为兜底
            if (LoginHelper.isLogin()) {
                try {
                    Object tenantIdObj = StpUtil.getExtra(LoginHelper.TENANT_KEY);
                    if (tenantIdObj != null) {
                        tenantId = String.valueOf(tenantIdObj);
                        log.warn("从SaToken extra兜底获取到租户ID: {}, cacheName={}", tenantId, name);
                    }
                } catch (Exception e) {
                    log.warn("从SaToken extra获取租户ID失败: {}", e.getMessage());
                }
            }
            
            // 如果仍然为空，抛出异常
            if (StringUtils.isBlank(tenantId)) {
                throw new IllegalStateException("无法获取有效的租户ID，缓存名称: " + name + "，登录状态: " + LoginHelper.isLogin());
            }
        }
        if (StringUtils.startsWith(name, tenantId)) {
            return super.getCache(name);
        }
        return super.getCache(tenantId + ":" + name);
    }
}
