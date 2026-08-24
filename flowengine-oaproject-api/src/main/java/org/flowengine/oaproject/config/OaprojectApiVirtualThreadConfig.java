package org.flowengine.oaproject.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * OA项目API模块 虚拟线程配置（JDK 25）
 * <p>
 * 高性能约束（JDK 25虚拟线程）：
 * - 使用虚拟线程处理OA项目API高并发操作
 * - 适用于项目任务、里程碑、文档管理等I/O密集型任务
 * - 每个虚拟线程占用约1KB栈空间（vs传统线程约1MB）
 *
 * @author 陈伟华
 * @note 20260402-陈伟华-新增：JDK 25虚拟线程配置
 */
@Configuration
public class OaprojectApiVirtualThreadConfig {
    private static final Logger log = LoggerFactory.getLogger(OaprojectApiVirtualThreadConfig.class);

    private static ThreadFactory virtualThreadFactory(String namePrefix) {
        AtomicInteger counter = new AtomicInteger(1);
        return Thread.ofVirtual()
                .name(namePrefix + "-vthread-", counter.getAndIncrement())
                .factory();
    }

    /**
     * 项目管理虚拟线程池
     * - 适用：项目CRUD、项目成员管理、项目设置
     * - 虚拟线程按需创建，支撑高并发项目管理
     */
    @Bean("oaprojectApiProjectVirtualThreadPool")
    public ExecutorService oaprojectApiProjectVirtualThreadPool() {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        log.info("[OAProjectAPI] 项目管理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 里程碑管理虚拟线程池
     * - 适用：里程碑创建、里程碑更新、里程碑提醒
     * - 虚拟线程按需创建
     */
    @Bean("oaprojectApiMilestoneVirtualThreadPool")
    public ExecutorService oaprojectApiMilestoneVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("oaprojectapi-milestone");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[OAProjectAPI] 里程碑管理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 文档管理虚拟线程池
     * - 适用：文档上传、文档协作、文档版本管理
     * - 虚拟线程按需创建
     */
    @Bean("oaprojectApiDocumentVirtualThreadPool")
    public ExecutorService oaprojectApiDocumentVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("oaprojectapi-document");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[OAProjectAPI] 文档管理虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }

    /**
     * 风险跟踪虚拟线程池
     * - 适用：风险识别、风险评估、风险应对跟踪
     * - 虚拟线程按需创建
     */
    @Bean("oaprojectApiRiskVirtualThreadPool")
    public ExecutorService oaprojectApiRiskVirtualThreadPool() {
        ThreadFactory factory = virtualThreadFactory("oaprojectapi-risk");
        ExecutorService executor = Executors.newThreadPerTaskExecutor(factory);
        log.info("[OAProjectAPI] 风险跟踪虚拟线程池初始化完成（虚拟线程PerTask模式）");
        return executor;
    }
}
