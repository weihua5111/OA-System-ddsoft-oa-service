package org.flowengine.community.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.TimeUnit;

/**
 * 社区模块 Caffeine 本地缓存配置
 * <p>
 * 高性能规范第四章4.2节要求：
 * - L1 Caffeine缓存：容量1000-10000条，TTL 1-5分钟
 * - 命中率目标 > 60%
 * - 适用：热点数据、不经常变更的配置
 * <p>
 * 配置开关：flowengine.community.cache.enabled（默认true）
 */
@AutoConfiguration
public class CommunityCaffeineConfig {

    /**
     * 问卷列表 L1 缓存
     * <p>
     * 配置：
     * - 最大条目：5000
     * - 写入后过期：1分钟
     * - 权重：基于key长度
     * - 统计：开启
     */
    @Bean("questionnaireListCache")
    public Cache<String, Object> questionnaireListCache() {
        return Caffeine.newBuilder()
                .maximumSize(5000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 问卷详情 L1 缓存
     */
    @Bean("questionnaireDetailCache")
    public Cache<Long, Object> questionnaireDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(2000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 电子书列表 L1 缓存
     */
    @Bean("ebookListCache")
    public Cache<String, Object> ebookListCache() {
        return Caffeine.newBuilder()
                .maximumSize(5000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 电子书详情 L1 缓存
     */
    @Bean("ebookDetailCache")
    public Cache<Long, Object> ebookDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(2000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 阅读中章节 L1 缓存（30秒，保证阅读流畅性）
     */
    @Bean("chapterContentCache")
    public Cache<Long, Object> chapterContentCache() {
        return Caffeine.newBuilder()
                .maximumSize(1000)
                .expireAfterWrite(30, TimeUnit.SECONDS)
                .recordStats()
                .build();
    }

    /**
     * 用户书架 L1 缓存（1分钟，用户数据变化频繁）
     */
    @Bean("shelfCache")
    public Cache<String, Object> shelfCache() {
        return Caffeine.newBuilder()
                .maximumSize(5000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 文章列表 L1 缓存
     */
    @Bean("articleListCache")
    public Cache<String, Object> articleListCache() {
        return Caffeine.newBuilder()
                .maximumSize(5000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 文章详情 L1 缓存
     */
    @Bean("articleDetailCache")
    public Cache<Long, Object> articleDetailCache() {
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
     * <p>
     * 20261019-安全整改（@Bean 跨类撞名）：原名 {@code questionDetailCache} 与
     * {@code flowengine-market-api} 的 {@code MarketCaffeineConfig#questionDetailCache}
     * 完全同名，而 application.yml 开了 {@code allow-bean-definition-overriding: true}，
     * 两份定义会被静默覆盖、谁生效取决于 classpath 扫描顺序（不稳定）。
     * 本方法的键类型是 {@code Long}，market 那份是 {@code String}，
     * 全仓唯一消费者 {@code MarketCacheService} 用 {@code @Qualifier("questionDetailCache")}
     * 注入并声明为 {@code Cache<String, Object>}，用的键也是 {@code String}。
     * <p>
     * 泛型会在运行时被擦除，所以今天即便本 bean 抢到名字也不会立刻抛 ClassCastException，
     * 但它把一个「社区侧、Long 键、无人使用」的缓存挂到了 market 模块按名注入的入口上。
     * 此处改为模块内唯一名，消除撞名；本 bean 全仓无消费者，重命名不影响任何调用点。
     */
    @Bean("communityQuestionDetailCache")
    public Cache<Long, Object> communityQuestionDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(2000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 投票详情 L1 缓存
     */
    @Bean("voteDetailCache")
    public Cache<Long, Object> voteDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(1000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 用户信息 L1 缓存（30分钟）
     */
    @Bean("userInfoCache")
    public Cache<String, Object> userInfoCache() {
        return Caffeine.newBuilder()
                .maximumSize(3000)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 微博列表 L1 缓存（30秒）
     */
    @Bean("weiboListCache")
    public Cache<String, Object> weiboListCache() {
        return Caffeine.newBuilder()
                .maximumSize(5000)
                .expireAfterWrite(30, TimeUnit.SECONDS)
                .recordStats()
                .build();
    }

    /**
     * 微博详情 L1 缓存（1分钟）
     */
    @Bean("weiboDetailCache")
    public Cache<Long, Object> weiboDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(2000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }
}
