package org.flowengine.tool.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 系统工具模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理系统工具高并发操作
 * - 适用于代码生成、数据转换、工具调用等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 * <p>
 * 配置开关：flowengine.tool.virtualthread.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260402-陈伟华-新增：JDK 25虚拟线程配置
 */
@AutoConfiguration
public class ToolVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(ToolVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 代码生成虚拟线程池
     * - 适用：代码模板生成、代码逆向工程
     * - 虚拟线程按需创建，支撑高并发代码生成
     */
    @Bean("toolCodeGenVirtualThreadPool")
    public ExecutorService toolCodeGenVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Tool] 代码生成虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 数据转换虚拟线程池
     * - 适用：数据格式转换、数据映射处理
     * - 虚拟线程按需创建
     */
    @Bean("toolDataTransformVirtualThreadPool")
    public ExecutorService toolDataTransformVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("tool-transform");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Tool] 数据转换虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
