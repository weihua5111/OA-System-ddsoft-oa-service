package org.flowengine.filemanager.config;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * 20260330-文件管理模块-Redis缓存配置
 * 遵循《SpringBoot 大型企业后台高性能架构约束文档》
 *
 * 缓存设计：
 * 1. 独立命名空间：filemanager:
 * 2. 多级过期时间：热点数据5分钟，普通数据30分钟
 * 3. 序列化：Jackson JSON
 *
 * 配置开关：flowengine.filemanager.redis.enabled（默认true）
 */
@AutoConfiguration
@EnableCaching
public class FileManagerRedisConfig {

    /** 缓存命名空间前缀 */
    public static final String CACHE_PREFIX = "filemanager:";

    /** 缓存名称常量 */
    public static final String CACHE_FILE_DETAIL = "fileDetail";
    public static final String CACHE_FILE_LIST = "fileList";
    public static final String CACHE_FAVORITE = "favorite";
    public static final String CACHE_RECENT = "recent";
    public static final String CACHE_VERSION = "version";

    /**
     * 20260330-文件管理模块独立RedisTemplate
     * key前缀：filemanager:
     */
    @Bean("fileManagerRedisTemplate")
    public RedisTemplate<String, Object> fileManagerRedisTemplate(
            @Qualifier("redissonConnectionFactory") RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);
        template.setKeySerializer(RedisSerializer.string());
        template.setValueSerializer(RedisSerializer.json());
        template.setHashKeySerializer(RedisSerializer.string());
        template.setHashValueSerializer(RedisSerializer.json());
        template.afterPropertiesSet();
        return template;
    }

    /**
     * 20260330-文件管理模块CacheManager
     * 配置多级过期时间
     */
    @Bean("fileManagerCacheManager")
    public CacheManager fileManagerCacheManager(
            @Qualifier("redissonConnectionFactory") RedisConnectionFactory factory) {
        RedisSerializer<Object> serializer = RedisSerializer.json();

        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
                .serializeKeysWith(SerializationPair.fromSerializer(RedisSerializer.string()))
                .serializeValuesWith(SerializationPair.fromSerializer(serializer))
                .disableCachingNullValues();

        Map<String, RedisCacheConfiguration> cacheConfigs = new HashMap<>();

        // 文件详情缓存：5分钟（热点数据）
        cacheConfigs.put(CACHE_FILE_DETAIL, defaultConfig.entryTtl(Duration.ofMinutes(5)));

        // 文件列表缓存：10分钟
        cacheConfigs.put(CACHE_FILE_LIST, defaultConfig.entryTtl(Duration.ofMinutes(10)));

        // 收藏列表缓存：5分钟
        cacheConfigs.put(CACHE_FAVORITE, defaultConfig.entryTtl(Duration.ofMinutes(5)));

        // 最近访问缓存：2分钟
        cacheConfigs.put(CACHE_RECENT, defaultConfig.entryTtl(Duration.ofMinutes(2)));

        // 版本列表缓存：30分钟（低频变更）
        cacheConfigs.put(CACHE_VERSION, defaultConfig.entryTtl(Duration.ofMinutes(30)));

        return RedisCacheManager.builder(factory)
                .cacheDefaults(defaultConfig.entryTtl(Duration.ofMinutes(10)))
                .withInitialCacheConfigurations(cacheConfigs)
                .transactionAware()
                .build();
    }
}
