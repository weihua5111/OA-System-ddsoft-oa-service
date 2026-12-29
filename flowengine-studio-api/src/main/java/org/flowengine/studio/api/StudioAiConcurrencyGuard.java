package org.flowengine.studio.api;

import org.flowengine.studio.application.ai.observability.StudioAiQueueMetricsSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Studio AI 请求的有界资源闸门。
 *
 * 依赖：Spring 配置、JDK 并发工具
 * 被依赖：StudioAiController
 * 约束：
 *   1. 线程池只限制全局运行中的 AI 请求；有界队列负责吸收短时突发，队列满时必须明确拒绝，不能静默丢请求。
 *   2. 租户和用户计数覆盖「运行中 + 排队中」的请求，避免单个租户把等待队列全部占满。
 *   3. Admission 的 release 必须幂等，因为正常完成、超时、断开连接可能同时触发多个清理回调。
 */
@Component
public class StudioAiConcurrencyGuard implements StudioAiQueueMetricsSource {

    @Value("${flowengine.studio.ai.global-max-concurrency:32}")
    private int globalMaxConcurrency = 32;
    @Value("${flowengine.studio.ai.queue-capacity:128}")
    private int queueCapacity = 128;
    @Value("${flowengine.studio.ai.tenant-max-concurrency:4}")
    private int tenantMaxConcurrency = 4;
    @Value("${flowengine.studio.ai.user-max-concurrency:2}")
    private int userMaxConcurrency = 2;
    private ThreadPoolExecutor executor;
    private final Map<String, AtomicInteger> tenantCounts = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> userCounts = new ConcurrentHashMap<>();

    /** Spring 注入配置后再创建线程池；测试通过 package-private 工厂避免启动完整 Spring 容器。 */
    @PostConstruct
    void init() {
        validateConfig();
        executor = newExecutor(globalMaxConcurrency, queueCapacity);
    }

    static StudioAiConcurrencyGuard forTest(TestConfig config) {
        StudioAiConcurrencyGuard guard = new StudioAiConcurrencyGuard();
        guard.globalMaxConcurrency = config.globalMaxConcurrency();
        guard.queueCapacity = config.queueCapacity();
        guard.tenantMaxConcurrency = config.tenantMaxConcurrency();
        guard.userMaxConcurrency = config.userMaxConcurrency();
        guard.init();
        return guard;
    }

    record TestConfig(int globalMaxConcurrency, int queueCapacity, int tenantMaxConcurrency, int userMaxConcurrency) {
    }

    private StudioAiConcurrencyGuard() {
    }

    private void validateConfig() {
        if (globalMaxConcurrency <= 0 || queueCapacity < 0 || tenantMaxConcurrency <= 0 || userMaxConcurrency <= 0) {
            throw new IllegalArgumentException("Studio AI 并发配置必须为正数，queue-capacity 可以为 0");
        }
    }

    private static ThreadPoolExecutor newExecutor(int maxConcurrency, int capacity) {
        BlockingQueue<Runnable> queue = capacity == 0
                ? new SynchronousQueue<>()
                : new ArrayBlockingQueue<>(capacity);
        return new ThreadPoolExecutor(
                maxConcurrency,
                maxConcurrency,
                0L,
                TimeUnit.MILLISECONDS,
                queue,
                namedThreadFactory(),
                new ThreadPoolExecutor.AbortPolicy()
        );
    }

    /**
     * 尝试占用租户与用户额度。返回 null 表示超出额度，调用方应向客户端返回可重试错误。
     */
    public Admission tryAcquire(String tenantId, String userId) {
        String tenantKey = normalize(tenantId, "000000");
        String userKey = tenantKey + ':' + normalize(userId, "anonymous");
        AtomicInteger tenantCounter = tenantCounts.computeIfAbsent(tenantKey, ignored -> new AtomicInteger());
        int tenantCurrent = tenantCounter.incrementAndGet();
        if (tenantCurrent > tenantMaxConcurrency) {
            decrement(tenantCounts, tenantKey, tenantCounter);
            return null;
        }

        AtomicInteger userCounter = userCounts.computeIfAbsent(userKey, ignored -> new AtomicInteger());
        int userCurrent = userCounter.incrementAndGet();
        if (userCurrent > userMaxConcurrency) {
            decrement(userCounts, userKey, userCounter);
            decrement(tenantCounts, tenantKey, tenantCounter);
            return null;
        }
        return new Admission(tenantKey, userKey, tenantCounter, userCounter);
    }

    public Future<?> submit(Runnable task) {
        return executor.submit(task);
    }

    @Override
    public int activeCount() {
        return executor.getActiveCount();
    }

    @Override
    public int queueSize() {
        return executor.getQueue().size();
    }

    @Override
    public int queueCapacity() {
        return queueCapacity;
    }

    public int poolSize() {
        return executor.getPoolSize();
    }

    @PreDestroy
    void shutdown() {
        if (executor == null) {
            return;
        }
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException error) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private void release(Admission admission) {
        decrement(tenantCounts, admission.tenantKey, admission.tenantCounter);
        decrement(userCounts, admission.userKey, admission.userCounter);
    }

    private static void decrement(Map<String, AtomicInteger> counters, String key, AtomicInteger counter) {
        int left = counter.decrementAndGet();
        if (left <= 0) {
            counters.remove(key, counter);
        }
    }

    private static String normalize(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static ThreadFactory namedThreadFactory() {
        AtomicInteger sequence = new AtomicInteger();
        return runnable -> {
            Thread thread = new Thread(runnable, "studio-ai-sse-" + sequence.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }

    public final class Admission implements AutoCloseable {
        private final String tenantKey;
        private final String userKey;
        private final AtomicInteger tenantCounter;
        private final AtomicInteger userCounter;
        private final AtomicBoolean released = new AtomicBoolean();

        private Admission(
                String tenantKey,
                String userKey,
                AtomicInteger tenantCounter,
                AtomicInteger userCounter
        ) {
            this.tenantKey = tenantKey;
            this.userKey = userKey;
            this.tenantCounter = tenantCounter;
            this.userCounter = userCounter;
        }

        @Override
        public void close() {
            if (released.compareAndSet(false, true)) {
                release(this);
            }
        }
    }
}
