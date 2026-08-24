package org.flowengine.carousel.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 轮播图模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理轮播图高并发操作
 * - 适用于轮播图加载、轮播图切换等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 *
 * @author 陈伟华
 * @note 20260402-陈伟华-新增：JDK 25虚拟线程配置
 */
@Configuration
public class CarouselVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(CarouselVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 轮播图加载虚拟线程池
     * - 适用：轮播图列表加载、轮播图详情获取
     * - 虚拟线程按需创建，支撑高并发轮播图访问
     */
    @Bean("carouselLoadVirtualThreadPool")
    public ExecutorService carouselLoadVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Carousel] 轮播图加载虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 轮播图处理虚拟线程池
     * - 适用：轮播图上传、轮播图编辑、轮播图排序
     * - 虚拟线程按需创建
     */
    @Bean("carouselProcessVirtualThreadPool")
    public ExecutorService carouselProcessVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("carousel-process");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Carousel] 轮播图处理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
