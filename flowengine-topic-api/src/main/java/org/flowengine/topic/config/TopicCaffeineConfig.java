package org.flowengine.topic.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Topic模块 Caffeine本地缓存配置
 * <p>
 * 高性能约束（JDK 25 + Caffeine 3.1.8）：
 * - L1本地缓存：专题、应用专题、工作专题等数据
 * - L2分布式缓存：Redis（已配置）
 * - 多级缓存架构：L1(Caffeine) -> L2(Redis) -> DB
 *
 * @author 陈伟华
 * @note 20260402-新增：L1 Caffeine本地缓存实现
 */
@Configuration
public class TopicCaffeineConfig {

    // ==================== 缓存名称常量 ====================

    /** 专题缓存 */
    public static final String CACHE_TOPIC_SPECIAL = "topic:special:info";

    /** 应用专题缓存 */
    public static final String CACHE_TOPIC_APP = "topic:app:special";

    /** 工作专题缓存 */
    public static final String CACHE_TOPIC_WORK = "topic:work:special";

    /** 服务专题缓存 */
    public static final String CACHE_TOPIC_SERVICE = "topic:service:info";

    // ==================== L1 Caffeine缓存Bean ====================

    /**
     * 专题本地缓存（L1）
     * - 容量：2000条
     * - TTL：15分钟
     * - 适用：专题配置
     */
    @Bean("topicSpecialCache")
    public Cache<String, Object> topicSpecialCache() {
        return Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 应用专题本地缓存（L1）
     * - 容量：2000条
     * - TTL：15分钟
     * - 适用：应用专题数据
     */
    @Bean("topicAppSpecialCache")
    public Cache<String, Object> topicAppSpecialCache() {
        return Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 工作专题本地缓存（L1）
     * - 容量：2000条
     * - TTL：15分钟
     * - 适用：工作专题数据
     */
    @Bean("topicWorkSpecialCache")
    public Cache<String, Object> topicWorkSpecialCache() {
        return Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 服务专题本地缓存（L1）
     * - 容量：1000条
     * - TTL：15分钟
     * - 适用：服务专题数据
     */
    @Bean("topicServiceCache")
    public Cache<String, Object> topicServiceCache() {
        return Caffeine.newBuilder()
                .maximumSize(1_000)
                .expireAfterWrite(15, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }
}
