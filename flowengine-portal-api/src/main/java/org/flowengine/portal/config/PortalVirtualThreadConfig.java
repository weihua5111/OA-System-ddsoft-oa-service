package org.flowengine.portal.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 门户模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理门户高并发操作
 * - 适用于门户页面渲染、组件加载、数据聚合等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 *
 * @author 陈伟华
 * @note 20260402-陈伟华-新增：JDK 25虚拟线程配置
 */
@Configuration
public class PortalVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(PortalVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 门户页面渲染虚拟线程池
     * - 适用：门户页面组装、布局渲染、个性化定制
     * - 虚拟线程按需创建，支撑高并发门户访问
     */
    @Bean("portalRenderVirtualThreadPool")
    public ExecutorService portalRenderVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Portal] 门户页面渲染虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 门户组件加载虚拟线程池
     * - 适用：门户组件初始化、组件数据加载
     * - 虚拟线程按需创建
     */
    @Bean("portalComponentVirtualThreadPool")
    public ExecutorService portalComponentVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("portal-component");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Portal] 门户组件加载虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 门户数据聚合虚拟线程池
     * - 适用：跨模块数据聚合、门户数据缓存
     * - 虚拟线程按需创建
     */
    @Bean("portalDataAggregationVirtualThreadPool")
    public ExecutorService portalDataAggregationVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("portal-aggregation");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Portal] 门户数据聚合虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
