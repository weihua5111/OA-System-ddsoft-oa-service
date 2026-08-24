package org.flowengine.topic.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 专题模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理专题高并发操作
 * - 适用于专题内容管理、专题推荐等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 *
 * @author 陈伟华
 * @note 20260402-陈伟华-新增：JDK 25虚拟线程配置
 */
@Configuration
public class TopicVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(TopicVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 专题管理虚拟线程池
     * - 适用：专题创建、专题内容管理、专题审核
     * - 虚拟线程按需创建，支撑高并发专题管理
     */
    @Bean("topicManageVirtualThreadPool")
    public ExecutorService topicManageVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[Topic] 专题管理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 专题推荐虚拟线程池
     * - 适用：专题推荐算法、内容推荐排序
     * - 虚拟线程按需创建
     */
    @Bean("topicRecommendVirtualThreadPool")
    public ExecutorService topicRecommendVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("topic-recommend");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[Topic] 专题推荐虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
