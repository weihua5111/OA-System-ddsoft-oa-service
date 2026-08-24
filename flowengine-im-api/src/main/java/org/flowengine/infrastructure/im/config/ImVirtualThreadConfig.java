package org.flowengine.infrastructure.im.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * IM模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理高并发IO操作
 * - 替代传统线程处理消息推送、WebSocket及IO密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 *
 * @author 陈伟华
 * @note 20260401-阙文锶-新增，JDK 25虚拟线程配置
 */
@Configuration
public class ImVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(ImVirtualThreadConfig.class);

    /**
     * 虚拟线程工厂
     */
    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 消息发送虚拟线程池
     * - 适用：消息发送、WebSocket推送等IO密集型任务
     * - 无上限线程数（虚拟线程按需创建）
     */
    @Bean("imMessageVirtualThreadPool")
    public ExecutorService imMessageVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[IM] 消息发送虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 异步消息处理虚拟线程池
     * - 适用：消息存储、历史记录清理等异步任务
     * - 有界队列，虚拟线程按需创建
     */
    @Bean("imAsyncVirtualThreadPool")
    public ExecutorService imAsyncVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("im-async");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[IM] 异步消息处理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 群发消息虚拟线程池
     * - 适用：群消息批量推送
     * - 虚拟线程按需创建
     */
    @Bean("imBroadcastVirtualThreadPool")
    public ExecutorService imBroadcastVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("im-broadcast");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[IM] 群发消息虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * WebSocket心跳虚拟线程池
     * - 适用：WebSocket心跳检测、连接管理等轻量任务
     * - 虚拟线程按需创建
     */
    @Bean("imWebSocketVirtualThreadPool")
    public ExecutorService imWebSocketVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("im-websocket");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[IM] WebSocket心跳虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 离线消息处理虚拟线程池
     * - 适用：离线消息管理、消息持久化
     * - 虚拟线程按需创建
     */
    @Bean("imOfflineVirtualThreadPool")
    public ExecutorService imOfflineVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("im-offline");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[IM] 离线消息处理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 搜索服务虚拟线程池
     * - 适用：消息搜索、全文检索
     * - 虚拟线程按需创建
     */
    @Bean("imSearchVirtualThreadPool")
    public ExecutorService imSearchVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("im-search");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[IM] 搜索服务虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 缓存刷新虚拟线程池
     * - 适用：缓存预热、缓存清理
     * - 虚拟线程按需创建
     */
    @Bean("imCacheRefreshVirtualThreadPool")
    public ExecutorService imCacheRefreshVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("im-cache");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[IM] 缓存刷新虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 指标收集虚拟线程池
     * - 适用：性能指标收集、监控数据上报
     * - 虚拟线程按需创建
     */
    @Bean("imMetricsVirtualThreadPool")
    public ExecutorService imMetricsVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("im-metrics");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[IM] 指标收集虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
