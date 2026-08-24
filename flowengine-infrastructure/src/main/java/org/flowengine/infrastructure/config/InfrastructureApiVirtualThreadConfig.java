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
 * API模块虚拟线程配置（JDK 25）
 * <p>
 * 迁移自 flowengine-api 模块，遵循 DDD 架构分层规范：
 * 线程池 Bean 属于 Infrastructure 层，不应放在 API 层。
 *
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理通用API高并发操作
 * - 适用于API调用聚合、API限流处理、API日志记录等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 * <p>
 * 配置开关：flowengine.infrastructure.api.virtualthread.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260402-陈伟华-新增：JDK 25虚拟线程配置
 * @note 20260412-迁移：从 flowengine-api 迁移至 Infrastructure 层
 */
@AutoConfiguration
public class InfrastructureApiVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(InfrastructureApiVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * API调用处理虚拟线程池
     * - 适用：API调用聚合、API参数处理、API响应封装
     * - 虚拟线程按需创建，支撑高并发API调用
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
     */
    @Bean("apiRateLimitVirtualThreadPool")
    public ExecutorService apiRateLimitVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("api-ratelimit");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Infrastructure] API限流处理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
