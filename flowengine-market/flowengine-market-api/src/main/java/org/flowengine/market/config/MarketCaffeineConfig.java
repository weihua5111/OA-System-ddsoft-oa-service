package org.flowengine.market.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Market模块 Caffeine 本地缓存配置
 * <p>
 * 高性能规范第四章4.2节要求：
 * - L1 Caffeine缓存：容量1000-10000条，TTL 1-5分钟
 * - 命中率目标 > 60%
 * - 适用：热点数据、不经常变更的配置
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Configuration
public class MarketCaffeineConfig {

    /**
     * 招标列表 L1 缓存
     */
    @Bean("tenderListCache")
    public Cache<String, Object> tenderListCache() {
        return Caffeine.newBuilder()
                .maximumSize(5000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 招标详情 L1 缓存
     */
    @Bean("tenderDetailCache")
    public Cache<String, Object> tenderDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(2000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 课程列表 L1 缓存
     */
    @Bean("courseListCache")
    public Cache<String, Object> courseListCache() {
        return Caffeine.newBuilder()
                .maximumSize(5000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 课程详情 L1 缓存
     */
    @Bean("courseDetailCache")
    public Cache<String, Object> courseDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(2000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 图书列表 L1 缓存
     */
    @Bean("bookListCache")
    public Cache<String, Object> bookListCache() {
        return Caffeine.newBuilder()
                .maximumSize(5000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 图书详情 L1 缓存
     */
    @Bean("bookDetailCache")
    public Cache<String, Object> bookDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(2000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 问答列表 L1 缓存
     */
    @Bean("questionListCache")
    public Cache<String, Object> questionListCache() {
        return Caffeine.newBuilder()
                .maximumSize(5000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 问答详情 L1 缓存
     */
    @Bean("questionDetailCache")
    public Cache<String, Object> questionDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(2000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 百科词条列表 L1 缓存
     */
    @Bean("wikiListCache")
    public Cache<String, Object> wikiListCache() {
        return Caffeine.newBuilder()
                .maximumSize(5000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 百科词条详情 L1 缓存
     */
    @Bean("wikiDetailCache")
    public Cache<String, Object> wikiDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(2000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 应用列表 L1 缓存
     */
    @Bean("appListCache")
    public Cache<String, Object> appListCache() {
        return Caffeine.newBuilder()
                .maximumSize(5000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 应用详情 L1 缓存
     */
    @Bean("appDetailCache")
    public Cache<String, Object> appDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(2000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 用户信息 L1 缓存（30分钟）
     */
    @Bean("marketUserInfoCache")
    public Cache<String, Object> marketUserInfoCache() {
        return Caffeine.newBuilder()
                .maximumSize(3000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    // ==================== Gap补全缓存 Bean ====================

    /**
     * 公告列表 L1 缓存
     */
    @Bean("noticeListCache")
    public Cache<String, Object> noticeListCache() {
        return Caffeine.newBuilder()
                .maximumSize(5000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 公告详情 L1 缓存
     */
    @Bean("noticeDetailCache")
    public Cache<String, Object> noticeDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(2000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 分类列表 L1 缓存
     */
    @Bean("categoryListCache")
    public Cache<String, Object> categoryListCache() {
        return Caffeine.newBuilder()
                .maximumSize(3000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 排行榜列表 L1 缓存
     */
    @Bean("rankingListCache")
    public Cache<String, Object> rankingListCache() {
        return Caffeine.newBuilder()
                .maximumSize(3000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 论坛帖子列表 L1 缓存
     */
    @Bean("forumPostListCache")
    public Cache<String, Object> forumPostListCache() {
        return Caffeine.newBuilder()
                .maximumSize(5000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 论坛帖子详情 L1 缓存
     */
    @Bean("forumPostDetailCache")
    public Cache<String, Object> forumPostDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(3000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }
}
