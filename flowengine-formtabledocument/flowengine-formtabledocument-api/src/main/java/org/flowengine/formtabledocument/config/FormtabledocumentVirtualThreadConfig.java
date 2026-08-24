package org.flowengine.formtabledocument.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 表单表格文档模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理表单表格文档高并发操作
 * - 适用于文档生成、文档导出、表格数据处理等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 *
 * @author 陈伟华
 * @note 20260402-陈伟华-新增：JDK 25虚拟线程配置
 */
@Configuration
public class FormtabledocumentVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(FormtabledocumentVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 文档生成虚拟线程池
     * - 适用：Word/Excel文档生成、报表模板渲染
     * - 虚拟线程按需创建，支撑高并发文档生成
     */
    @Bean("formtabledocumentGenerateVirtualThreadPool")
    public ExecutorService formtabledocumentGenerateVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[FormTableDocument] 文档生成虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 文档导出虚拟线程池
     * - 适用：文档批量导出、文档格式转换
     * - 虚拟线程按需创建
     */
    @Bean("formtabledocumentExportVirtualThreadPool")
    public ExecutorService formtabledocumentExportVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("formtabledocument-export");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[FormTableDocument] 文档导出虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
