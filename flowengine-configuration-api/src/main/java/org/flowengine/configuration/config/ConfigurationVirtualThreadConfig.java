package org.flowengine.configuration.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 系统配置模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理系统配置高并发操作
 * - 适用于配置加载、配置更新、配置校验等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 *
 * @author 陈伟华
 * @note 20260402-陈伟华-新增：JDK 25虚拟线程配置
 */
@Configuration
public class ConfigurationVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(ConfigurationVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 配置加载虚拟线程池
     * - 适用：配置中心加载、配置缓存预热
     * - 虚拟线程按需创建，支撑高并发配置访问
     */
    @Bean("configurationLoadVirtualThreadPool")
    public ExecutorService configurationLoadVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Configuration] 配置加载虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 配置更新虚拟线程池
     * - 适用：配置修改、配置版本管理、配置发布
     * - 虚拟线程按需创建
     */
    @Bean("configurationUpdateVirtualThreadPool")
    public ExecutorService configurationUpdateVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("configuration-update");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Configuration] 配置更新虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
