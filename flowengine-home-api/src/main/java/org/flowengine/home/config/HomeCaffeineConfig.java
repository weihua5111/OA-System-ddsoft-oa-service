package org.flowengine.home.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.TimeUnit;

/**
 * Home模块 Caffeine本地缓存配置
 * <p>
 * 高性能约束（JDK 25 + Caffeine 3.1.8）：
 * - L1本地缓存：首页面板、用户收藏、用户分组等
 * - L2分布式缓存：Redis（已配置）
 * - 多级缓存架构：L1(Caffeine) -> L2(Redis) -> DB
 * <p>
 * 配置开关：flowengine.home.cache.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260402-新增：L1 Caffeine本地缓存实现
 */
@AutoConfiguration
public class HomeCaffeineConfig {

    // ==================== 缓存名称常量 ====================

    /** 首页面板缓存 */
    public static final String CACHE_HOME_PANEL = "home:panel:info";

    /** 用户收藏缓存 */
    public static final String CACHE_USER_FAVORITE = "home:user:favorite";

    /** 用户分组缓存 */
    public static final String CACHE_USER_GROUP = "home:user:group";

    /** 常用功能缓存 */
    public static final String CACHE_USER_OFTEN = "home:user:often";

    /** 用户选择器缓存 */
    public static final String CACHE_USER_SELECTOR = "home:user:selector";

    // ==================== L1 Caffeine缓存Bean ====================

    /**
     * 首页面板本地缓存（L1）
     * - 容量：5000条
     * - TTL：10分钟
     * - 适用：首页面板配置
     */
    @Bean("homePanelCache")
    public Cache<String, Object> homePanelCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 用户收藏本地缓存（L1）
     * - 容量：10000条
     * - TTL：5分钟
     * - 适用：用户收藏数据
     */
    @Bean("homeUserFavoriteCache")
    public Cache<String, Object> homeUserFavoriteCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 用户分组本地缓存（L1）
     * - 容量：5000条
     * - TTL：15分钟
     * - 适用：用户分组数据
     */
    @Bean("homeUserGroupCache")
    public Cache<String, Object> homeUserGroupCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 常用功能本地缓存（L1）
     * - 容量：5000条
     * - TTL：5分钟
     * - 适用：用户常用功能
     */
    @Bean("homeUserOftenCache")
    public Cache<String, Object> homeUserOftenCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 用户选择器本地缓存（L1）
     * - 容量：10000条
     * - TTL：10分钟
     * - 适用：用户选择器数据
     */
    @Bean("homeUserSelectorCache")
    public Cache<String, Object> homeUserSelectorCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }
}
