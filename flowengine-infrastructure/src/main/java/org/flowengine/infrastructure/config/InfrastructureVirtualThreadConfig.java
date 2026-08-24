package org.flowengine.infrastructure.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 基础设施层配置：虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束，（JDK 25虚拟线程）：
 * - 使用虚拟线程处理基础设施层高并发操作
 * - 适用于缓存读写、缓存预热、缓存清理等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 * <p>
 * 配置开关：flowengine.infrastructure.virtualthread.enabled（默认true）
 *
 * @author ChenWeihua
 * @note 20260402-陈伟华-新增，JDK 25虚拟线程配置
 */
@AutoConfiguration
public class InfrastructureVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(InfrastructureVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 缓存操作虚拟线程池
     * - 适用：缓存读写、缓存预热、缓存清理
     * - 虚拟线程按需创建，支持高并发缓存操作
     */
    @Bean("infrastructureCacheVirtualThreadPool")
    public ExecutorService infrastructureCacheVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Infrastructure] 缓存操作虚拟线程池初始化完成（虚拟线程perTask模式）");
        return executor;
    }

    /**
     * 日志处理虚拟线程池
     * - 适用：异步日志写入、日志聚合、日志分析
     * - 虚拟线程按需创建
     */
    @Bean("infrastructureLogVirtualThreadPool")
    public ExecutorService infrastructureLogVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("infrastructure-log");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Infrastructure] 日志处理虚拟线程池初始化完成（虚拟线程perTask模式）");
        return executor;
    }

    // ==================== API 层迁移的虚拟线程池 Bean（20260412） ====================
    // 迁移自 flowengine-api/org.flowengine.api.config.ApiVirtualThreadConfig

    /**
     * API调用处理虚拟线程池
     * - 适用：API调用聚合、API参数处理、API响应封装
     * - 虚拟线程按需创建，支撑高并发API调用
     * - 迁移自 flowengine-api 模块
     */
    @Bean("apiCallVirtualThreadPool")
    public ExecutorService apiCallVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Infrastructure] API调用处理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * API限流处理虚拟线程池
     * - 适用：限流计算、限流标记、限流日志
     * - 虚拟线程按需创建
     * - 迁移自 flowengine-api 模块
     */
    @Bean("apiRateLimitVirtualThreadPool")
    public ExecutorService apiRateLimitVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("api-ratelimit");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Infrastructure] API限流处理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
