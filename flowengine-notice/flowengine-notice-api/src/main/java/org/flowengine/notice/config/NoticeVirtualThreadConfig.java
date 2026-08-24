package org.flowengine.notice.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 通知公告模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理通知公告高并发操作
 * - 适用于通知发布、通知推送、通知归档等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 * <p>
 * 配置开关：flowengine.notice.virtualthread.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260402-陈伟华-新增：JDK 25虚拟线程配置
 */
@AutoConfiguration
public class NoticeVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(NoticeVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 通知发布虚拟线程池
     * - 适用：通知创建、通知编辑、通知发布
     * - 虚拟线程按需创建，支撑高并发通知发布
     */
    @Bean("noticePublishVirtualThreadPool")
    public ExecutorService noticePublishVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Notice] 通知发布虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 通知推送虚拟线程池
     * - 适用：通知推送、消息提醒、站内信发送
     * - 虚拟线程按需创建
     */
    @Bean("noticePushVirtualThreadPool")
    public ExecutorService noticePushVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("notice-push");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Notice] 通知推送虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
