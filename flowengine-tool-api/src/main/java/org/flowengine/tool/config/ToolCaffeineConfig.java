package org.flowengine.tool.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.TimeUnit;

/**
 * Tool模块 Caffeine本地缓存配置
 * <p>
 * 高性能约束（JDK 25 + Caffeine 3.1.8）：
 * - L1本地缓存：工具栏、悬浮框、二维码等数据
 * - L2分布式缓存：Redis（已配置）
 * - 多级缓存架构：L1(Caffeine) -> L2(Redis) -> DB
 * <p>
 * 配置开关：flowengine.tool.cache.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260402-新增：L1 Caffeine本地缓存实现
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */@AutoConfiguration

@Deprecated
public class ToolCaffeineConfig {

    // ==================== 缓存名称常量 ====================

    /** 工具栏缓存 */
    public static final String CACHE_TOOL_CATALOGUE = "tool:catalogue:info";

    /** 悬浮框缓存 */
    public static final String CACHE_TOOL_BOUNCING = "tool:bouncing:info";

    /** 二维码缓存 */
    public static final String CACHE_TOOL_QRCODE = "tool:qrcode:info";

    /** 足迹缓存 */
    public static final String CACHE_TOOL_FOOTPRINT = "tool:footprint:info";

    /** Tab页签缓存 */
    public static final String CACHE_TOOL_TABS = "tool:tabs:info";

    /** 悬浮球缓存 */
    public static final String CACHE_TOOL_SUSPENSION = "tool:suspension:info";

    // ==================== L1 Caffeine缓存Bean ====================

    /**
     * 工具栏本地缓存（L1）
     * - 容量：1000条
     * - TTL：30分钟
     * - 适用：工具栏配置
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("toolCatalogueCache")
    public Cache<String, Object> toolCatalogueCache() {
        return Caffeine.newBuilder()
                .maximumSize(1_000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 悬浮框本地缓存（L1）
     * - 容量：500条
     * - TTL：30分钟
     * - 适用：悬浮框配置
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("toolBouncingCache")
    public Cache<String, Object> toolBouncingCache() {
        return Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 二维码本地缓存（L1）
     * - 容量：5000条
     * - TTL：15分钟
     * - 适用：二维码数据
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("toolQrcodeCache")
    public Cache<String, Object> toolQrcodeCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 足迹本地缓存（L1）
     * - 容量：10000条
     * - TTL：10分钟
     * - 适用：用户足迹数据
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("toolFootprintCache")
    public Cache<String, Object> toolFootprintCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * Tab页签本地缓存（L1）
     * - 容量：2000条
     * - TTL：15分钟
     * - 适用：Tab页签数据
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("toolTabsCache")
    public Cache<String, Object> toolTabsCache() {
        return Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 悬浮球本地缓存（L1）
     * - 容量：500条
     * - TTL：30分钟
     * - 适用：悬浮球配置
 * <p><b>20261009-chenweihua 迁移说明：</b>当前 0 引用（业务代码未接入），属于预留配置。
 * 已全局迁移至 { org.flowengine.common.tenant.manager.TenantRedisCacheManager}。
 * <ul>
 *   <li>新缓存需求：请使用 Spring Cache 注解（/），自动走 Redis，无需模块级配置</li>
 *   <li>若本模块确需独立 CacheManager：参考 flowengine-studio-api/config/StudioCacheConfig.java 创建专属 RedisCacheManager</li>
 *   <li>本文件保留以方便后续业务接入时复用 cacheName 常量，但 bean 已废弃</li>
 * </ul>
 */    @Bean("toolSuspensionCache")
    public Cache<String, Object> toolSuspensionCache() {
        return Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }
}
