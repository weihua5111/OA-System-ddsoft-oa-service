package org.flowengine.common.tenant.config;

import cn.dev33.satoken.dao.SaTokenDao;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import org.flowengine.common.tenant.core.TenantSaTokenDao;
import org.flowengine.common.tenant.handle.PlusTenantLineHandler;
import org.flowengine.common.tenant.manager.TenantRedisCacheManager;
import org.flowengine.common.tenant.properties.TenantProperties;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.RedisConnectionFactory;

/**
 * 租户配置类
 *
 * @author 陈伟华
 */
@Configuration
@EnableConfigurationProperties(TenantProperties.class)
@ConditionalOnProperty(value = "tenant.enable", havingValue = "true")
public class TenantConfig {

    @ConditionalOnClass(TenantLineInnerInterceptor.class)
    @AutoConfiguration
    static class MybatisPlusConfiguration {

        /**
         * 多租户插件
         */
        @Bean
        public TenantLineInnerInterceptor tenantLineInnerInterceptor(TenantProperties tenantProperties) {
            return new TenantLineInnerInterceptor(new PlusTenantLineHandler(tenantProperties));
        }

    }

    /**
     * 多租户 Redis 缓存管理器
     * <p>20261009-chenweihua：由 TenantSpringCacheManager（ConcurrentMapCacheManager 本地内存）
     * 改为 TenantRedisCacheManager（RedisCacheManager 分布式），保留多租户 key 前缀隔离。
     * 所有未显式指定 cacheManager 的 @Cacheable/@CacheEvict 注解全部落到 Redis，
     * @CacheEvict 立即删除 Redis key，无本地缓存延迟窗口。
     */
    @Primary
    @Bean
    public CacheManager tenantCacheManager(RedisConnectionFactory connectionFactory) {
        return new TenantRedisCacheManager(connectionFactory);
    }

    /**
     * 多租户鉴权dao实现
     */
    @Primary
    @Bean
    public SaTokenDao tenantSaTokenDao() {
        return new TenantSaTokenDao();
    }

}
