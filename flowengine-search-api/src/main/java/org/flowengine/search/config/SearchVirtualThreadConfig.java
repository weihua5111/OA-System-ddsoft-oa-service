package org.flowengine.search.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 搜索引擎模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理搜索高并发操作
 * - 适用于全文检索、搜索建议、搜索统计等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 *
 * @author 陈伟华
 * @note 20260402-陈伟华-新增：JDK 25虚拟线程配置
 */
@Configuration
public class SearchVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(SearchVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 搜索查询虚拟线程池
     * - 适用：全文检索、搜索建议、分词处理
     * - 虚拟线程按需创建，支撑高并发搜索操作
     */
    @Bean("searchQueryVirtualThreadPool")
    public ExecutorService searchQueryVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Search] 搜索查询虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 搜索索引虚拟线程池
     * - 适用：索引构建、索引更新、索引优化
     * - 虚拟线程按需创建
     */
    @Bean("searchIndexVirtualThreadPool")
    public ExecutorService searchIndexVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("search-index");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Search] 搜索索引虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
