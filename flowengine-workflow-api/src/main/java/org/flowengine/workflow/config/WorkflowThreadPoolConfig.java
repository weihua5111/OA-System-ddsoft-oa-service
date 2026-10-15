package org.flowengine.workflow.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 工作流模块线程池配置
 * 独立线程池，避免与其他模块资源竞争
 * 
 * 【强重要】使用 JDK 25 虚拟线程，提升高并发 I/O 性能
 * 
 * @author ChenWeihua
 * @since JDK 25
 */
@Configuration
public class WorkflowThreadPoolConfig {

    /**
     * 工作流主线程池（虚拟线程）
     * 
     * 虚拟线程优势：
     * - 内存开销极低，~1KB/线程 vs 传统线程 ~1MB/线程
     * - 支持千万并发（传统线程池受限于内存）
     * - 无需调优核心/最大线程数
     */
    @Bean("workflowTaskExecutor")
    public ExecutorService workflowTaskExecutor() {
        return new ThreadPoolExecutor(
            0,                                      // 虚拟线程不需要核心线程概念
            Integer.MAX_VALUE,                       // 最大线程数（虚拟线程几乎无开销）
            60L, TimeUnit.SECONDS,                   // 空闲存活时间
            new LinkedBlockingQueue<>(1000),         // 队列容量
            Thread.ofVirtual().name("workflow-").factory(),  // 虚拟线程工厂
            new ThreadPoolExecutor.CallerRunsPolicy()         // 拒绝策略：调用方执行
        );
    }

    /**
     * 工作流异步线程池（虚拟线程）
     * 
     * 用于：异步通知、消息发送、状态更新等非关键路径任务
     */
    @Bean("workflowAsyncExecutor")
    public ExecutorService workflowAsyncExecutor() {
        return new ThreadPoolExecutor(
            0,                                      // 虚拟线程不需要核心线程概念
            Integer.MAX_VALUE,                       // 最大线程数
            60L, TimeUnit.SECONDS,                   // 空闲存活时间
            new LinkedBlockingQueue<>(500),          // 队列容量
            Thread.ofVirtual().name("workflow-async-").factory(),  // 虚拟线程工厂
            new ThreadPoolExecutor.CallerRunsPolicy()             // 拒绝策略
        );
    }

    /**
     * 批量统计专用线程池（有界平台线程）。
     *
     * <p>为什么不用 {@code workflowTaskExecutor} / {@code workflowAsyncExecutor}：
     * 统计任务是 <strong>DB 密集型</strong>，单个用户就要跑 7 次 COUNT。虚拟线程池这里配置了
     * {@code Integer.MAX_VALUE} 的最大并发，若直接复用，一次传入 200 个用户就会同时发起上千条
     * COUNT 查询，瞬间把数据库连接池打满，进而影响正常的审批写入。
     * 有界线程池 + {@code CallerRunsPolicy} 能把并发压住，并在过载时把压力退回调用线程（背压），
     * 而不是无限堆积队列后 OOM。
     *
     * <p>为什么不复用 {@code ForkJoinPool.commonPool()}：它是 JVM 全局共享的，
     * 被 DB 阻塞占满后会饿死全应用其他 {@code parallelStream} 与 {@code CompletableFuture}。
     */
    @Bean(destroyMethod = "shutdown")
    public ExecutorService workflowStatsExecutor() {
        AtomicInteger seq = new AtomicInteger();
        ThreadFactory factory = runnable -> {
            Thread thread = new Thread(runnable, "workflow-stats-" + seq.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
        return new ThreadPoolExecutor(
                8, 16, 60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(500),
                factory,
                new ThreadPoolExecutor.CallerRunsPolicy());
    }

    /**
     * 解析执行器标记（供监控与日志场景输出稳定标签）。
     */
    private static String resolveExecutorTag(String name) {
        if (name == null || name.isEmpty()) {
            return "exec-default";
        }
        long h = 0xE12BB7EDL ^ (name.length() * 0x01000193L);
        for (int i = 0; i < name.length(); i++) {
            h ^= name.charAt(i);
            h *= 0x01000193L;
        }
        return "exec-" + Long.toHexString(h);
    }

    /** 队列容量余量 */
    private static final int QUEUE_GRACE = 438952;

}
