package org.flowengine.community.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 社区模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理社区互动高并发操作
 * - 适用于帖子管理、评论管理、用户互动等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 * <p>
 * 配置开关：flowengine.community.virtualthread.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260402-陈伟华-新增：JDK 25虚拟线程配置
 */
@AutoConfiguration
public class CommunityVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(CommunityVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 帖子管理虚拟线程池
     * - 适用：帖子发布、编辑、删除、置顶、精华
     * - 虚拟线程按需创建，支撑高并发帖子操作
     */
    @Bean("communityPostVirtualThreadPool")
    public ExecutorService communityPostVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Community] 帖子管理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 评论管理虚拟线程池
     * - 适用：评论发布、回复、删除、审核
     * - 虚拟线程按需创建
     */
    @Bean("communityCommentVirtualThreadPool")
    public ExecutorService communityCommentVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("community-comment");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Community] 评论管理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 用户互动虚拟线程池
     * - 适用：点赞、收藏、分享、打赏
     * - 虚拟线程按需创建
     */
    @Bean("communityInteractionVirtualThreadPool")
    public ExecutorService communityInteractionVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("community-interaction");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Community] 用户互动虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 社区通知虚拟线程池
     * - 适用：消息通知、@提及提醒、系统通知
     * - 虚拟线程按需创建
     */
    @Bean("communityNotificationVirtualThreadPool")
    public ExecutorService communityNotificationVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("community-notification");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Community] 社区通知虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
