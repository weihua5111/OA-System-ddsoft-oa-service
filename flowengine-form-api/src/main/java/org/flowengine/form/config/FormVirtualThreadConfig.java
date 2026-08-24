package org.flowengine.form.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 表单模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理表单高并发操作
 * - 适用于表单设计、表单提交、表单审批等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 * <p>
 * 配置开关：flowengine.form.virtualthread.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260402-陈伟华-新增：JDK 25虚拟线程配置
 */
@AutoConfiguration
public class FormVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(FormVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 表单设计虚拟线程池
     * - 适用：表单模板创建、表单组件配置、表单版本管理
     * - 虚拟线程按需创建，支撑高并发表单设计
     */
    @Bean("formDesignVirtualThreadPool")
    public ExecutorService formDesignVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Form] 表单设计虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 表单提交虚拟线程池
     * - 适用：表单数据提交、表单数据验证、表单附件上传
     * - 虚拟线程按需创建
     */
    @Bean("formSubmitVirtualThreadPool")
    public ExecutorService formSubmitVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("form-submit");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Form] 表单提交虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 表单审批虚拟线程池
     * - 适用：表单审批流转、审批意见填写、审批历史记录
     * - 虚拟线程按需创建
     */
    @Bean("formApprovalVirtualThreadPool")
    public ExecutorService formApprovalVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("form-approval");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Form] 表单审批虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 表单统计虚拟线程池
     * - 适用：表单数据统计、报表生成、数据导出
     * - 虚拟线程按需创建
     */
    @Bean("formStatisticsVirtualThreadPool")
    public ExecutorService formStatisticsVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("form-statistics");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Form] 表单统计虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
