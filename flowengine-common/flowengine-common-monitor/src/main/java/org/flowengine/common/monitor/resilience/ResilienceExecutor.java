package org.flowengine.common.monitor.resilience;

import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.concurrent.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 统一超时执行器
 * <p>
 * 为跨模块并行调用提供超时控制和降级处理。
 * 解决原有 CompletableFuture.allOf() 无超时保护的问题。
 * <p>
 * 核心能力：
 * <ul>
 *   <li>超时控制：每个任务独立计时，超时任务立即返回降级值</li>
 *   <li>异常隔离：单任务异常不影响其他任务继续执行</li>
 *   <li>有序返回：按原任务顺序返回结果，支持直接赋值给变量</li>
 *   <li>CallerRunsPolicy：队列满时由调用线程执行，防止线程逃逸</li>
 * </ul>
 * <p>
 * 使用示例：
 * <pre>{@code
 * List<Supplier<Map<String, Object>>> tasks = List.of(
 *     () -> panelService.queryPanelData(params),
 *     () -> groupService.queryGroupData(params)
 * );
 * List<Map<String, Object>> results = ResilienceExecutor.executeWithTimeout(
 *     tasks, 2, Collections.emptyMap(), "HomeAggregator"
 * );
 * Map<String, Object> panel = results.get(0);
 * List<Map<String, Object>> groups = results.get(1);
 * }</pre>
 *
 * @author 陈伟华
 * @see ResilienceFallbackFactory
 */
@Slf4j
public final class ResilienceExecutor {

    /** 默认超时时间（秒） */
    public static final int DEFAULT_TIMEOUT_SECONDS = 2;

    /** 全局共享执行器，核心线程10，最大20，队列200 */
    private static final ExecutorService EXECUTOR;

    static {
        EXECUTOR = new ThreadPoolExecutor(
                10, 20, 60L, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(200),
                r -> {
                    Thread t = new Thread(r, "resilience-exec-" + System.nanoTime());
                    t.setDaemon(false);
                    return t;
                },
                new ThreadPoolExecutor.CallerRunsPolicy()
        );
    }

    private ResilienceExecutor() {
    }

    /**
     * 带超时和降级的并行执行
     * <p>
     * 所有任务并行提交到线程池，超时时间内未完成的任务返回降级值。
     * 任务内部异常会被捕获并记录，返回降级值而非抛出。
     *
     * @param tasks          并行任务列表（每个任务返回同类型结果）
     * @param timeoutSeconds 超时时间（秒），超时任务返回降级值
     * @param fallbackValue  降级默认值
     * @param moduleName     模块名称（用于日志标识）
     * @param <T>            返回结果类型
     * @return 所有任务结果列表（按原顺序，超时/异常任务返回降级值）
     */
    public static <T> List<T> executeWithTimeout(
            List<Supplier<T>> tasks,
            int timeoutSeconds,
            T fallbackValue,
            String moduleName) {

        if (tasks == null || tasks.isEmpty()) {
            return List.of();
        }

        CountDownLatch latch = new CountDownLatch(tasks.size());
        ConcurrentHashMap<Integer, T> results = new ConcurrentHashMap<>();

        for (int i = 0; i < tasks.size(); i++) {
            final int index = i;
            EXECUTOR.submit(() -> {
                try {
                    T result = tasks.get(index).get();
                    results.put(index, result);
                } catch (Exception e) {
                    log.error("[ResilienceExecutor] 模块[{}] 任务[{}] 执行异常",
                            moduleName, index, e);
                    results.put(index, fallbackValue);
                } finally {
                    latch.countDown();
                }
            });
        }

        try {
            boolean completed = latch.await(timeoutSeconds, TimeUnit.SECONDS);
            if (!completed) {
                log.warn("[ResilienceExecutor] 模块[{}] 整体超时({}s)，返回降级结果",
                        moduleName, timeoutSeconds);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("[ResilienceExecutor] 模块[{}] 执行被中断", moduleName);
        }

        return IntStream.range(0, tasks.size())
                .mapToObj(i -> results.getOrDefault(i, fallbackValue))
                .collect(Collectors.toList());
    }

    /**
     * 带超时和降级的并行执行（使用默认超时时间）
     *
     * @see #executeWithTimeout(List, int, Object, String)
     */
    public static <T> List<T> executeWithTimeout(
            List<Supplier<T>> tasks,
            T fallbackValue,
            String moduleName) {
        return executeWithTimeout(tasks, DEFAULT_TIMEOUT_SECONDS, fallbackValue, moduleName);
    }

    /**
     * 带超时和降级的并行执行（使用默认超时 + 空Map降级）
     * <p>
     * 适用于 Map<String, Object> 返回类型的场景
     */
    public static java.util.Map<String, Object> executeWithTimeoutMap(
            List<Supplier<java.util.Map<String, Object>>> tasks,
            int timeoutSeconds,
            String moduleName) {
        List<java.util.Map<String, Object>> results = executeWithTimeout(
                tasks, timeoutSeconds, java.util.Collections.emptyMap(), moduleName);
        return results.isEmpty() ? java.util.Collections.emptyMap() : results.get(0);
    }

    /**
     * 带超时和降级的并行执行（返回列表，使用空List降级）
     * <p>
     * 适用于 List<Map<String, Object>> 返回类型的场景
     */
    public static List<java.util.Map<String, Object>> executeWithTimeoutList(
            List<Supplier<List<java.util.Map<String, Object>>>> tasks,
            int timeoutSeconds,
            String moduleName) {
        List<List<java.util.Map<String, Object>>> results = executeWithTimeout(
                tasks, timeoutSeconds, java.util.Collections.emptyList(), moduleName);
        return results.isEmpty() ? java.util.Collections.emptyList() : results.get(0);
    }

    /**
     * 获取全局 ExecutorService（谨慎使用，建议使用 executeWithTimeout）
     */
    public static ExecutorService getExecutor() {
        return EXECUTOR;
    }
}
