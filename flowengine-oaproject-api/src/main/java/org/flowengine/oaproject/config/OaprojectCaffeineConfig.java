package org.flowengine.oaproject.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.TimeUnit;

/**
 * OAProject基础 Caffeine本地缓存配置（原 flowengine-oapproject 父pom配置类，20260412 迁移）
 * <p>
 * 高性能约束（JDK 25 + Caffeine 3.1.8）：
 * - L1本地缓存：项目、任务、会议等OA数据
 * - L2分布式缓存：Redis（已配置）
 * - 多级缓存架构：L1(Caffeine) -> L2(Redis) -> DB
 * <p>
 * 配置开关：flowengine.oaproject.cache.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260412-迁移：原 OaprojectCaffeineConfig（flowengine-oapproject父pom）
 */
@AutoConfiguration
@EnableCaching
public class OaprojectCaffeineConfig {

    // ==================== 缓存名称常量 ====================

    /** 项目信息缓存 */
    public static final String CACHE_PROJECT = "oaproject:project:info";

    /** 任务列表缓存 */
    public static final String CACHE_TASK_LIST = "oaproject:task:list";

    /** 任务详情缓存 */
    public static final String CACHE_TASK_DETAIL = "oaproject:task:detail";

    /** 会议信息缓存 */
    public static final String CACHE_MEETING = "oaproject:meeting:info";

    /** 会议日程缓存 */
    public static final String CACHE_MEETING_SCHEDULE = "oaproject:meeting:schedule";

    // ==================== L1 Caffeine缓存Bean ====================

    /**
     * 项目信息本地缓存（L1）
     * - 容量：2000条
     * - TTL：10分钟
     * - 适用：项目基本信息
     */
    @Bean("oaprojectProjectCache")
    public Cache<String, Object> oaprojectProjectCache() {
        return Caffeine.newBuilder()
                .maximumSize(2_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 任务列表本地缓存（L1）
     * - 容量：10000条
     * - TTL：2分钟
     * - 适用：任务列表查询
     */
    @Bean("oaprojectTaskListCache")
    public Cache<String, Object> oaprojectTaskListCache() {
        return Caffeine.newBuilder()
                .maximumSize(10_000)
                .expireAfterWrite(2, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 任务详情本地缓存（L1）
     * - 容量：5000条
     * - TTL：5分钟
     * - 适用：任务详情查询
     */
    @Bean("oaprojectTaskDetailCache")
    public Cache<String, Object> oaprojectTaskDetailCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 会议信息本地缓存（L1）
     * - 容量：3000条
     * - TTL：10分钟
     * - 适用：会议基本信息
     */
    @Bean("oaprojectMeetingCache")
    public Cache<String, Object> oaprojectMeetingCache() {
        return Caffeine.newBuilder()
                .maximumSize(3_000)
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }

    /**
     * 会议日程本地缓存（L1）
     * - 容量：5000条
     * - TTL：5分钟
     * - 适用：会议日程查询
     */
    @Bean("oaprojectMeetingScheduleCache")
    public Cache<String, Object> oaprojectMeetingScheduleCache() {
        return Caffeine.newBuilder()
                .maximumSize(5_000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats()
                .build();
    }
}