package org.flowengine.filemanager.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 文件管理模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理文件管理高并发操作
 * - 适用于文件上传、文件下载、文件预览等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 * <p>
 * 配置开关：flowengine.filemanager.virtualthread.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260402-陈伟华-新增：JDK 25虚拟线程配置
 */
@AutoConfiguration
public class FilemanagerVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(FilemanagerVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 文件上传虚拟线程池
     * - 适用：文件上传、分片上传、断点续传
     * - 虚拟线程按需创建，支撑高并发文件上传
     */
    @Bean("filemanagerUploadVirtualThreadPool")
    public ExecutorService filemanagerUploadVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Filemanager] 文件上传虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 文件下载虚拟线程池
     * - 适用：文件下载、批量下载、大文件下载
     * - 虚拟线程按需创建
     */
    @Bean("filemanagerDownloadVirtualThreadPool")
    public ExecutorService filemanagerDownloadVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("filemanager-download");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Filemanager] 文件下载虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 文件预览虚拟线程池
     * - 适用：文档预览、图片预览、PDF预览转换
     * - 虚拟线程按需创建
     */
    @Bean("filemanagerPreviewVirtualThreadPool")
    public ExecutorService filemanagerPreviewVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("filemanager-preview");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Filemanager] 文件预览虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 文件处理虚拟线程池
     * - 适用：文件转码、文件压缩、缩略图生成
     * - 虚拟线程按需创建
     */
    @Bean("filemanagerProcessVirtualThreadPool")
    public ExecutorService filemanagerProcessVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("filemanager-process");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Filemanager] 文件处理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
