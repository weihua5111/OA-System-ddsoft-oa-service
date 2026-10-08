package org.flowengine.studio.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.RedisSerializer;

import java.time.Duration;

/**
 * Studio 模块 Redis 缓存配置。
 * <p>
 * 20261009-chenweihua：由 Caffeine 本地缓存改为 Redis 分布式缓存。
 * 原因：Caffeine 的 expireAfterWrite(1分钟) 导致保存后 @CacheEvict 失效存在延迟窗口，
 * 用户反馈"等一会刷新才正常"；改为 Redis 后 @CacheEvict(allEntries=true) 立即删除所有匹配 key，
 * 保证保存后预览即时刷新，同时保留缓存层降低 DB 压力。
 * <p>
 * 序列化：key 用 String，value 用 JSON（兼容复杂对象如 StudioPreviewBundle）。
 * TTL：5 分钟（平衡即时性与缓存命中率，保存时 @CacheEvict 主动失效，TTL 只防孤儿数据）。
 *
 * @author chenweihua
 */
@Slf4j
@Configuration
@EnableCaching
public class StudioCacheConfig {

    public static final String PREVIEW_BUNDLE_CACHE = "studioPreviewBundle";

    /**
     * Studio 预览包 Redis 缓存管理器。
     * <p>
     * 使用 Redis 替代 Caffeine 的核心优势：
     * 1. @CacheEvict(allEntries=true) 会立即执行 KEYS/SCAN + DEL，无延迟窗口
     * 2. 分布式一致：多实例部署时所有节点共享同一缓存视图
     * 3. 可观测：Redis MONITOR / 慢查询可定位缓存问题
     */
    @Bean("studioCacheManager")
    public CacheManager studioCacheManager(RedisConnectionFactory connectionFactory) {
        RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(5))
                .serializeKeysWith(
                        RedisSerializationContext.SerializationPair.fromSerializer(
                                RedisSerializer.string()))
                .serializeValuesWith(
                        RedisSerializationContext.SerializationPair.fromSerializer(
                                RedisSerializer.json()))
                .disableCachingNullValues();

        RedisCacheManager manager = RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(config)
                .withCacheConfiguration(PREVIEW_BUNDLE_CACHE, config)
                .transactionAware()
                .build();

        log.info("[StudioCache] Redis 缓存初始化完成，cache={}, ttl=5m, serializer=json", PREVIEW_BUNDLE_CACHE);
        return manager;
    }
}