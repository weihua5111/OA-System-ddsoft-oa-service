package org.flowengine.common.isolation.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * FlowEngine 模块隔离配置属性
 * <p>
 * 提供模块级缓存、线程池、限流器的配置管理。
 * 配置前缀: flowengine.isolation
 *
 * @author 陈伟华
 * @since 2026-04-14
 */
@Data
@Component
@ConfigurationProperties(prefix = "flowengine.isolation")
public class ModuleIsolationProperties {

    /**
     * 是否启用模块隔离
     */
    private boolean enabled = true;

    /**
     * 模块前缀（用于隔离命名空间）
     */
    private String modulePrefix = "flowengine";

    /**
     * 缓存隔离配置
     */
    private CacheIsolation cache = new CacheIsolation();

    /**
     * 线程池隔离配置
     */
    private ThreadPoolIsolation threadPool = new ThreadPoolIsolation();

    /**
     * 限流器隔离配置
     */
    private RateLimiterIsolation rateLimiter = new RateLimiterIsolation();

    @Data
    public static class CacheIsolation {
        /**
         * 是否启用缓存隔离
         */
        private boolean enabled = true;

        /**
         * 缓存命名空间前缀
         */
        private String namespacePrefix = "cache";

        /**
         * 默认 TTL（分钟）
         */
        private int defaultTtlMinutes = 5;

        /**
         * 默认最大容量
         */
        private long defaultMaxSize = 10_000;
    }

    @Data
    public static class ThreadPoolIsolation {
        /**
         * 是否启用线程池隔离
         */
        private boolean enabled = true;

        /**
         * 核心线程数
         */
        private int corePoolSize = 10;

        /**
         * 最大线程数
         */
        private int maxPoolSize = 50;

        /**
         * 队列容量
         */
        private int queueCapacity = 1000;

        /**
         * 空闲线程存活时间（秒）
         */
        private int keepAliveSeconds = 60;

        /**
         * 是否使用虚拟线程
         */
        private boolean useVirtualThreads = true;
    }

    @Data
    public static class RateLimiterIsolation {
        /**
         * 是否启用限流器隔离
         */
        private boolean enabled = true;

        /**
         * 默认限流率（每秒请求数）
         */
        private double defaultRate = 100.0;

        /**
         * 默认突发容量
         */
        private int defaultBurstCapacity = 200;

        /**
         * 默认超时时间（毫秒）
         */
        private long defaultTimeoutMs = 1000;
    }
}