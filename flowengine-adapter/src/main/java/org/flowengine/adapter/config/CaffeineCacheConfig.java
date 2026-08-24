package org.flowengine.adapter.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Caffeine 本地缓存配置（L1 缓存）
 *
 * 六边形架构设计：
 * - 作为输出适配器，为应用层提供高性能本地缓存
 * - 多级缓存架构：L1 Caffeine（本地） -> L2 Redis（分布式）
 *
 * 设计原则：
 * - 缓存 key 格式：{模块}:{业务域}:{主键}
 * - 默认过期时间：5-30 分钟（热点数据）或 30-120 分钟（普通数据）
 * - 缓存容量：10000 条（可调整）
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Slf4j
@Configuration
@EnableCaching
public class CaffeineCacheConfig {

    /**
     * 创建 Caffeine 缓存管理器
     *
     * @return CacheManager
     */
    @Bean
    public CacheManager caffeineCacheManager() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager();
        cacheManager.setCaffeine(Caffeine.newBuilder()
                .initialCapacity(1000)           // 初始容量 1000 条
                .maximumSize(10000)              // 最大容量 10000 条
                .expireAfterWrite(5, TimeUnit.MINUTES)  // 写入后 5 分钟过期
                .recordStats()                   // 开启统计
        );
        log.info("Caffeine 本地缓存配置初始化完成，最大容量: 10000");
        return cacheManager;
    }

    /**
     * 创建短过期缓存配置（热点数据）
     * 过期时间：5 分钟
     */
    @Bean("shortExpireCacheManager")
    public CacheManager shortExpireCacheManager() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager();
        cacheManager.setCaffeine(Caffeine.newBuilder()
                .initialCapacity(500)
                .maximumSize(5000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
        );
        log.info("短过期缓存配置初始化完成，TTL: 5分钟");
        return cacheManager;
    }

    /**
     * 创建中等过期缓存配置（普通数据）
     * 过期时间：30 分钟
     */
    @Bean("mediumExpireCacheManager")
    public CacheManager mediumExpireCacheManager() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager();
        cacheManager.setCaffeine(Caffeine.newBuilder()
                .initialCapacity(1000)
                .maximumSize(10000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
        );
        log.info("中等过期缓存配置初始化完成，TTL: 30分钟");
        return cacheManager;
    }
}