package org.flowengine.application.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 应用层里程碑式虚拟线程配置（JDK 25）
 * <p>
 * 高性能限制（JDK 25虚拟线程）：
 * - 使用虚拟线程处理应用服务编排和跨模块事务协调
 * - 适用于服务编排队列、跨模块调用等操作
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 * <p>
 * 配置开关：flowengine.application.virtualthread.enabled（默认true）
 *
 * @author ChenWeihua
 * @note 20260402-陈伟华-新增：JDK 25虚拟线程配置
 */
@AutoConfiguration
public class ApplicationVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(ApplicationVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 应用服务编排虚拟线程池
     * - 适用：服务编排流程、多步骤业务处理
     * - 虚拟线程按需创建，优先高并发服务编排
     */
    @Bean("applicationOrchestrationVirtualThreadPool")
    public ExecutorService applicationOrchestrationVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Application] 应用服务编排虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 跨模块事务协调虚拟线程池
     * - 适用：分布式事务协调、TCC业务处理
     * - 虚拟线程按需创建
     */
    @Bean("applicationTransactionVirtualThreadPool")
    public ExecutorService applicationTransactionVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("app-transaction");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Application] 跨模块事务协调虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 业务命令处理虚拟线程池
     * - 适用：CQRS命令处理、业务操作执行
     * - 虚拟线程按需创建
     */
    @Bean("applicationCommandVirtualThreadPool")
    public ExecutorService applicationCommandVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("app-command");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Application] 业务命令处理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 查询处理虚拟线程池
     * - 适用：CQRS查询处理、复杂查询执行
     * - 虚拟线程按需创建
     */
    @Bean("applicationQueryVirtualThreadPool")
    public ExecutorService applicationQueryVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("app-query");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Application] 查询处理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
