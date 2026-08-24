package org.flowengine.home.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 首页模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理首页高并发操作
 * - 适用于首页数据聚合、快捷入口加载等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 * <p>
 * 配置开关：flowengine.home.virtualthread.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260402-陈伟华-新增：JDK 25虚拟线程配置
 */
@AutoConfiguration
public class HomeVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(HomeVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 首页数据聚合虚拟线程池
     * - 适用：多模块数据聚合、仪表盘数据加载
     * - 虚拟线程按需创建，支撑高并发首页访问
     */
    @Bean("homeDataAggregationVirtualThreadPool")
    public ExecutorService homeDataAggregationVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Home] 首页数据聚合虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 快捷入口加载虚拟线程池
     * - 适用：快捷菜单加载、应用入口配置
     * - 虚拟线程按需创建
     */
    @Bean("homeShortcutVirtualThreadPool")
    public ExecutorService homeShortcutVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("home-shortcut");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Home] 快捷入口加载虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
