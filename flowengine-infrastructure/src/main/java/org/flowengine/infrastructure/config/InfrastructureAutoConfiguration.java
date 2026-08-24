package org.flowengine.infrastructure.config;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.cache.oa.menu.OaMenuCaffeineCache;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.RedisTemplate;

/**
 * Infrastructure 模块自动配置
 * <p>
 * 遵循 DDD 依赖倒置原则：Application 层通过 Spring AutoConfiguration 注入 Infrastructure Bean，
 * 无需在 pom.xml 中声明对 flowengine-infrastructure 的直接依赖。
 *
 * <p>
 * 本配置类声明以下 Infrastructure Bean：
 * <ul>
 *   <li>{@link OaMenuCaffeineCache} - OA菜单Caffeine本地缓存（L1缓存）</li>
 * </ul>
 *
 * <p>
 * 其他 Bean 通过注解自动注册：
 * <ul>
 *   <li>{@code OaMenuCacheServiceImpl} - 通过 {@code @Service} 注册（L1+L2 多级缓存）</li>
 *   <li>{@code OaMenuRedisCache} - 通过 {@code @Component} 注册（L2 Redis 缓存）</li>
 *   <li>{@code OaMenuCaffeineCache} - 通过 {@code @Component} 注册（L1 Caffeine 缓存）</li>
 * </ul>
 *
 * <p>
 * 使用方式：
 * <ul>
 *   <li>在 flowengine-application 模块中，通过 {@code @Import(InfrastructureAutoConfiguration.class)} 注入</li>
 *   <li>或通过 Spring Boot AutoConfiguration 自动发现机制（需在 flowengine-infrastructure 的
 *       {@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports} 中注册）</li>
 * </ul>
 *
 * @author ChenWeihua
 * @note 20260411-新增，遵循 DDD 依赖倒置原则，通过 AutoConfiguration 注入 Infrastructure Bean
 */
@Slf4j
@Configuration
@ConditionalOnClass(RedisTemplate.class)
public class InfrastructureAutoConfiguration {

    /**
     * OA菜单Caffeine本地缓存（L1缓存）
     * <p>
     * 条件：仅当 RedisTemplate 存在于 classpath 时创建。
     * 通过 {@code @ConditionalOnMissingBean} 避免覆盖已有的同名 Bean。
     */
    @Bean
    @ConditionalOnMissingBean
    public OaMenuCaffeineCache oaMenuCaffeineCache() {
        log.info("[InfrastructureAutoConfiguration] 注册 OaMenuCaffeineCache Bean（L1本地缓存）");
        return new OaMenuCaffeineCache();
    }
}
