package org.flowengine.oaproject.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * OA项目模块 虚拟线程配置（JDK 25，原 flowengine-oapproject 父pom配置类，20260412 迁移）
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理OA项目高并发操作
 * - 适用于项目任务管理、工时统计、项目报表等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 * <p>
 * 配置开关：flowengine.oaproject.virtualthread.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260412-迁移：原 OaprojectVirtualThreadConfig（flowengine-oapproject父pom）
 */
@AutoConfiguration
public class OaprojectVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(OaprojectVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 项目任务管理虚拟线程池
     * - 适用：任务创建、任务分配、任务进度跟踪
     * - 虚拟线程按需创建，支撑高并发任务操作
     */
    @Bean("oaprojectTaskVirtualThreadPool")
    public ExecutorService oaprojectTaskVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[OAProject] 项目任务管理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 工时统计虚拟线程池
     * - 适用：工时填报、工时审批、工时统计报表
     * - 虚拟线程按需创建
     */
    @Bean("oaprojectTimesheetVirtualThreadPool")
    public ExecutorService oaprojectTimesheetVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("oaproject-timesheet");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[OAProject] 工时统计虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 项目报表虚拟线程池
     * - 适用：项目进度报表、资源使用报表、绩效统计
     * - 虚拟线程按需创建
     */
    @Bean("oaprojectReportVirtualThreadPool")
    public ExecutorService oaprojectReportVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("oaproject-report");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[OAProject] 项目报表虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}