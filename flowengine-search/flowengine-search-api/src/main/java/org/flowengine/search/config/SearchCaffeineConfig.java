package org.flowengine.search.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Search模块 Caffeine本地缓存配置
 * <p>
 * 高性能约束（JDK 25 + Caffeine 3.1.8）：
 * - L1本地缓存：搜索结果、搜索历史、搜索收藏等数据
 * - L2分布式缓存：Redis（已配置）
 * - 多级缓存架构：L1(Caffeine) -> L2(Redis) -> DB
 *
 * @author 陈伟华
 * @note 20260402-新增：L1 Caffeine本地缓存实现
 */
@Configuration
public class SearchCaffeineConfig {

    // ==================== 缓存名称常量 ====================

    /** 搜索结果缓存 */
    public static final String CACHE_SEARCH_RESULT = "search:result:data";

    /** 搜索历史缓存 */
    public static final String CACHE_SEARCH_HISTORY = "search:history:info";

    /** 搜索收藏缓存 */
    public static final String CACHE_SEARCH_FAVORITE = "search:favorite:info";

    /** 搜索趋势缓存 */
    public static final String CACHE_SEARCH_TRENDING = "search:trending:info";

    /** 搜索分享缓存 */
    public static final String CACHE_SEARCH_SHARE = "search:share:info";

    /** 搜索索引配置缓存 */
    public static final String CACHE_SEARCH_INDEX_CONFIG = "search:index:config";

    // ==================== L1 Caffeine缓存Bean ====================

    /**
     * 搜索结果本地缓存（L1）
     * - 容量：10000条
     * - TTL：2分钟
     * - 适用：搜索结果数据
     */
    @Bean("searchResultCache")
    public Cache<String, Object> searchResultCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 搜索历史本地缓存（L1）
     * - 容量：10000条
     * - TTL：15分钟
     * - 适用：用户搜索历史
     */
    @Bean("searchHistoryCache")
    public Cache<String, Object> searchHistoryCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 搜索收藏本地缓存（L1）
     * - 容量：5000条
     * - TTL：15分钟
     * - 适用：用户搜索收藏
     */
    @Bean("searchFavoriteCache")
    public Cache<String, Object> searchFavoriteCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 搜索趋势本地缓存（L1）
     * - 容量：1000条
     * - TTL：5分钟
     * - 适用：搜索热词
     */
    @Bean("searchTrendingCache")
    public Cache<String, Object> searchTrendingCache() {
        return Caffeine.newBuilder()
                .maximumSize(1_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 搜索分享本地缓存（L1）
     * - 容量：2000条
     * - TTL：15分钟
     * - 适用：搜索分享数据
     */
    @Bean("searchShareCache")
    public Cache<String, Object> searchShareCache() {
        return Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 搜索索引配置本地缓存（L1）
     * - 容量：500条
     * - TTL：30分钟
     * - 适用：搜索索引配置
     */
    @Bean("searchIndexConfigCache")
    public Cache<String, Object> searchIndexConfigCache() {
        return Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }
}
