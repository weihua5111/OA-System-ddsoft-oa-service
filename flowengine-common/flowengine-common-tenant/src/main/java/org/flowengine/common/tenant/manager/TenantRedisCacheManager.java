package org.flowengine.common.tenant.manager;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.plugins.InterceptorIgnoreHelper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.constant.GlobalConstants;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.RedisSerializer;

import java.time.Duration;
import java.util.Collection;

/**
 * 多租户 Redis 缓存管理器
 *
 * <p>20261009-chenweihua：替代 TenantSpringCacheManager（原 ConcurrentMapCacheManager 实现），
 * 将全局 Spring Cache 默认管理器迁移至 Redis，保留多租户 key 前缀隔离。
 *
 * <p>核心设计：
 * <ul>
 *   <li>委托 {@link RedisCacheManager} 处理所有 Redis 读写，保证与 Studio / FileManager 的缓存实现一致</li>
 *   <li>租户前缀逻辑完全复用 {@link TenantSpringCacheManager} 原有规则：
 *       非 {@code GLOBAL_REDIS_KEY}、不忽略租户线时，缓存名前面加 {@code tenantId:}</li>
 *   <li>序列化：key=String（含租户前缀），value=JSON（Jackson + 类型信息保留，兼容任意对象）</li>
 *   <li>TTL：统一默认 30 分钟兜底；{@code @CacheEvict} 在写操作后即时失效，TTL 只防孤儿数据</li>
 *   <li>transactionAware：事务提交后才执行缓存删除，避免事务回滚后缓存已空</li>
 * </ul>
 *
 * @author 陈伟华
 */
@Slf4j
public class TenantRedisCacheManager implements CacheManager {

    private final RedisCacheManager delegate;

    /**
     * 构造：创建内部 RedisCacheManager，配置 JSON 序列化 + 默认 TTL 30min + transactionAware。
     */
    public TenantRedisCacheManager(RedisConnectionFactory connectionFactory) {
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(30))
                .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(
                        RedisSerializer.string()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(
                        RedisSerializer.json()));

        this.delegate = RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(defaultConfig)
                .transactionAware()
                .build();

        log.info("[TenantRedisCacheManager] 初始化完成，默认 TTL=30min，序列化 key=String/value=JSON");
    }

    /**
     * 获取 Cache：先应用租户前缀，再委托给 RedisCacheManager。
     */
    @Override
    public Cache getCache(String name) {
        String modifiedName = applyTenantPrefix(name);
        return delegate.getCache(modifiedName);
    }

    /**
     * 返回所有已知的缓存名称（来自 delegate，为带租户前缀的形式）。
     */
    @Override
    public Collection<String> getCacheNames() {
        return delegate.getCacheNames();
    }

    /**
     * 应用租户前缀：复用 TenantSpringCacheManager 全部规则。
     */
    private String applyTenantPrefix(String name) {
        if (InterceptorIgnoreHelper.willIgnoreTenantLine("")) {
            return name;
        }
        if (StringUtils.contains(name, GlobalConstants.GLOBAL_REDIS_KEY)) {
            return name;
        }
        String tenantId = TenantHelper.getTenantId();
        if (StringUtils.isBlank(tenantId)) {
            // 20260908-陈伟华-租户ID为空时记录详细信息
            log.error("无法获取有效的租户id -> Null, cacheName={}, loginStatus={}, loginId={}",
                    name,
                    LoginHelper.isLogin(),
                    LoginHelper.isLogin() ? StpUtil.getLoginIdAsString() : "未登录");
            // 20260908-陈伟华-租户ID为空时抛出异常，确保问题被暴露，必须正确设置租户ID
            throw new IllegalStateException("无法获取有效的租户ID，缓存名称: " + name + "，登录状态: " + LoginHelper.isLogin());
        }
        if (StringUtils.startsWith(name, tenantId)) {
            return name;
        }
        return tenantId + ":" + name;
    }
}
