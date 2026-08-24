package org.flowengine.application.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.TimeUnit;

/**
 * Application层Caffeine本地缓存配置
 * <p>
 * 高性能限制（JDK 25 + Caffeine 3.1.8）：
 * - L1本地缓存：应用服务层DTO数据
 * - L2分布式缓存：Redis（已配置）
 * - 多级缓存架构：L1(Caffeine) -> L2(Redis) -> DB
 * <p>
 * 配置开关：flowengine.application.cache.enabled（默认true）
 *
 * @author ChenWeihua
 * @note 20260402-新增：L1 Caffeine本地缓存实现
 */
@AutoConfiguration
public class ApplicationCaffeineConfig {

    // ==================== 缓存名称常量 ====================

    /** 菜单应用服务缓存 */
    public static final String CACHE_OA_MENU_APP = "application:oa:menu";

    /** 菜单访问日志缓存 */
    public static final String CACHE_MENU_ACCESS_LOG = "application:menu:access:log";

    /** 菜单使用统计缓存 */
    public static final String CACHE_MENU_USAGE = "application:menu:usage";

    // ==================== L1 Caffeine缓存Bean ====================

    /**
     * 菜单应用服务本地缓存（L1）
     * - 容量：10000条
     * - TTL：15分钟
     * - 适用：菜单数据
     */
    @Bean("applicationOaMenuCache")
    public Cache<String, Object> applicationOaMenuCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 菜单访问日志本地缓存（L1）
     * - 容量：50000条
     * - TTL：5分钟
     * - 适用：菜单访问记录
     */
    @Bean("applicationMenuAccessLogCache")
    public Cache<String, Object> applicationMenuAccessLogCache() {
        return Caffeine.newBuilder()
                .maximumSize(50_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 菜单使用统计本地缓存（L1）
     * - 容量：5000条
     * - TTL：10分钟
     * - 适用：菜单使用统计
     */
    @Bean("applicationMenuUsageCache")
    public Cache<String, Object> applicationMenuUsageCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 菜单徽章本地缓存（L1）
     * - 容量：10000条
     * - TTL：2分钟
     * - 适用：菜单角标数据
     */
    @Bean("applicationMenuBadgeCache")
    public Cache<String, Object> applicationMenuBadgeCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 上下菜单本地缓存（L1）
     * - 容量：5000条
     * - TTL：15分钟
     * - 适用：右键菜单数据
     */
    @Bean("applicationContextMenuCache")
    public Cache<String, Object> applicationContextMenuCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }
}
