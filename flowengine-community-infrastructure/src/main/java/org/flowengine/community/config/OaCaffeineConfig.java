package org.flowengine.community.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.TimeUnit;

/**
 * OA模块 Caffeine 本地缓存配置
 * <p>
 * 配置开关：flowengine.community.caffeine.enabled（默认true）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@AutoConfiguration
@EnableCaching
public class OaCaffeineConfig {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(OaCaffeineConfig.class);

    /**
     * 任务列表缓存 (L1)
     * - 最大5000条
     * - 写入后1分钟过期
     */
    @Bean("taskListCache")
    public Cache<String, Object> taskListCache() {
        return Caffeine.newBuilder()
                .maximumSize(5000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 任务详情缓存 (L1)
     * - 最大2000条
     * - 写入后2分钟过期
     */
    @Bean("taskDetailCache")
    public Cache<String, Object> taskDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(2000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 任务统计缓存 (L1)
     * - 最大500条
     * - 写入后30秒过期
     */
    @Bean("taskStatCache")
    public Cache<String, Object> taskStatCache() {
        return Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(30, TimeUnit.SECONDS)
                .recordStats()
                .build();
    }

    /**
     * 项目列表缓存 (L1)
     */
    @Bean("projectListCache")
    public Cache<String, Object> projectListCache() {
        return Caffeine.newBuilder()
                .maximumSize(1000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 项目详情缓存 (L1)
     */
    @Bean("projectDetailCache")
    public Cache<String, Object> projectDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 会议列表缓存 (L1)
     */
    @Bean("meetingListCache")
    public Cache<String, Object> meetingListCache() {
        return Caffeine.newBuilder()
                .maximumSize(2000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 会议详情缓存 (L1)
     */
    @Bean("meetingDetailCache")
    public Cache<String, Object> meetingDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(1000)
                .expireAfterWrite(3, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 会议室缓存 (L1)
     */
    @Bean("meetingRoomCache")
    public Cache<String, Object> meetingRoomCache() {
        return Caffeine.newBuilder()
                .maximumSize(100)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 工作清单缓存 (L1)
     */
    @Bean("worklistCache")
    public Cache<String, Object> worklistCache() {
        return Caffeine.newBuilder()
                .maximumSize(3000)
                .expireAfterWrite(1, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 合同列表缓存 (L1)
     */
    @Bean("contractListCache")
    public Cache<String, Object> contractListCache() {
        return Caffeine.newBuilder()
                .maximumSize(1000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 合同详情缓存 (L1)
     */
    @Bean("contractDetailCache")
    public Cache<String, Object> contractDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 专题列表缓存 (L1)
     */
    @Bean("topicListCache")
    public Cache<String, Object> topicListCache() {
        return Caffeine.newBuilder()
                .maximumSize(2000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 专题详情缓存 (L1)
     */
    @Bean("topicDetailCache")
    public Cache<String, Object> topicDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(1000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 字典缓存 (L1)
     */
    @Bean("oaDictCache")
    public Cache<String, Object> oaDictCache() {
        return Caffeine.newBuilder()
                .maximumSize(200)
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 服务列表缓存 (L1)
     */
    @Bean("serviceListCache")
    public Cache<String, Object> serviceListCache() {
        return Caffeine.newBuilder()
                .maximumSize(1000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 服务详情缓存 (L1)
     */
    @Bean("serviceDetailCache")
    public Cache<String, Object> serviceDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 服务分类缓存 (L1)
     */
    @Bean("serviceCategoryCache")
    public Cache<String, Object> serviceCategoryCache() {
        return Caffeine.newBuilder()
                .maximumSize(100)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 平台列表缓存 (L1)
     */
    @Bean("platformListCache")
    public Cache<String, Object> platformListCache() {
        return Caffeine.newBuilder()
                .maximumSize(500)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 平台详情缓存 (L1)
     */
    @Bean("platformDetailCache")
    public Cache<String, Object> platformDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(200)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }
}
