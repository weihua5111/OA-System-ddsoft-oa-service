package org.flowengine.application.cqrs.executor;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 异步命令执行器
 * <p>
 * 职责：把命令投递到独立线程池异步执行，立即返回 future。
 * <p>
 * 使用场景：
 * <ul>
 *   <li>消息消费（MQ Consumer 调用 dispatch）</li>
 *   <li>定时任务（Schedule 调用 dispatch）</li>
 *   <li>事件驱动（领域事件触发后续命令）</li>
 * </ul>
 * <p>
 * 线程池配置：
 * <ul>
 *   <li>核心线程数 = CPU 核数 * 2</li>
 *   <li>最大线程数 = 核心 * 4</li>
 *   <li>队列 = 1000</li>
 *   <li>拒绝策略 = CallerRuns（背压）</li>
 * </ul>
 *
 * @author 陈伟华 Team
 * @since 2026-07-25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AsyncCommandExecutor {

    private final CqrsProperties properties;

    private ExecutorService executor;

    /** 跟踪所有未完成的 future，便于优雅停机 */
    private final ConcurrentMap<String, Future<?>> inflightFutures = new ConcurrentHashMap<>();

    /**
     * 初始化线程池（懒加载）
     */
    private synchronized ExecutorService ensureExecutor() {
        if (executor != null) {
            return executor;
        }
        int corePoolSize = Runtime.getRuntime().availableProcessors() * 2;
        int maxPoolSize = corePoolSize * 4;
        int queueCapacity = 1000;

        ThreadFactory threadFactory = new ThreadFactory() {
            private final AtomicLong counter = new AtomicLong(0);

            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "cqrs-async-" + counter.incrementAndGet());
                t.setDaemon(true);
                return t;
            }
        };

        executor = new ThreadPoolExecutor(
                corePoolSize, maxPoolSize,
                60L, TimeUnit.SECONDS,
                new java.util.concurrent.LinkedBlockingQueue<>(queueCapacity),
                threadFactory,
                new ThreadPoolExecutor.CallerRunsPolicy());

        log.info("AsyncCommandExecutor 初始化完成: corePoolSize={}, maxPoolSize={}, queueCapacity={}",
                corePoolSize, maxPoolSize, queueCapacity);
        return executor;
    }

    /**
     * 异步执行命令
     *
     * @param command 命令对象
     * @param dispatchFn dispatch 函数（一般是 dispatcher.dispatch）
     * @return CompletableFuture&lt;ICommandResult&gt;，调用方可继续 chain
     */
    public CompletableFuture<ICommandResult> executeAsync(ICommand command,
                                                         java.util.function.Function<ICommand, ICommandResult> dispatchFn) {
        if (!properties.isAsyncEnabled()) {
            throw new UnsupportedOperationException("异步执行未启用，请设置 flowengine.cqrs.async-enabled=true");
        }

        ExecutorService es = ensureExecutor();
        String commandId = command.getCommandId();

        CompletableFuture<ICommandResult> future = CompletableFuture.supplyAsync(() -> {
            try {
                return dispatchFn.apply(command);
            } catch (Exception e) {
                log.error("异步命令执行异常: commandId={}", commandId, e);
                return CommandResult.fail("CMD_SYSTEM_ERROR", "异步执行异常: " + e.getMessage());
            } finally {
                inflightFutures.remove(commandId);
            }
        }, es);

        inflightFutures.put(commandId, future);
        return future;
    }

    /**
     * 异步执行命令（带上下文）
     * <p>
     * 注：dispatchFn 应该是已经绑定了 ctx 的 lambda，此方法目前仅做参数透传。
     */
    public CompletableFuture<ICommandResult> executeAsync(DispatchContext ctx,
                                                          ICommand command,
                                                          java.util.function.Function<ICommand, ICommandResult> dispatchFn) {
        // ctx 暂存（如果 dispatchFn 是 dispatcher.dispatch，ctx 会被自动构建）
        // 此处不修改 attributes，避免侵入式变更
        return executeAsync(command, dispatchFn);
    }

    /**
     * 获取当前执行中任务数
     */
    public int getInflightCount() {
        return inflightFutures.size();
    }

    /**
     * 优雅停机：等待所有 in-flight 完成或超时（不超过 30 秒）
     * <p>
     * 流程：
     * <ol>
     *   <li>停止接收新任务（shutdown）</li>
     *   <li>等待 inflightFutures 中的所有任务完成（最多 30 秒）</li>
     *   <li>超时后强制取消</li>
     * </ol>
     */
    @PreDestroy
    public void shutdown() {
        if (executor == null) {
            return;
        }
        log.info("AsyncCommandExecutor 关闭中，等待 {} 个任务完成（最多30秒）...", inflightFutures.size());
        executor.shutdown();
        try {
            // 先等 inflightFutures 中的所有 future 完成
            long deadline = System.currentTimeMillis() + 30_000L;
            for (Future<?> f : inflightFutures.values()) {
                if (System.currentTimeMillis() > deadline) break;
                try {
                    f.get(Math.max(0, deadline - System.currentTimeMillis()), TimeUnit.MILLISECONDS);
                } catch (Exception ignored) {
                    // 已取消或失败，继续下一个
                }
            }
            // 再给线程池 5 秒兜底
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                int cancelled = 0;
                for (Future<?> f : inflightFutures.values()) {
                    f.cancel(true);
                    cancelled++;
                }
                log.warn("等待超时，强制取消 {} 个任务", cancelled);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
        }
        log.info("AsyncCommandExecutor 已关闭");
    }

    /**
     * 队列健康度（用于监控）
     */
    public ExecutorHealth health() {
        if (!(executor instanceof ThreadPoolExecutor tpe)) {
            return new ExecutorHealth(0, 0, 0, 0);
        }
        return new ExecutorHealth(
                tpe.getActiveCount(),
                tpe.getQueue().size(),
                tpe.getCorePoolSize(),
                tpe.getMaximumPoolSize());
    }

    /**
     * 线程池健康度
     */
    public record ExecutorHealth(int activeCount, int queueSize, int corePoolSize, int maxPoolSize) {
        public boolean isHealthy() {
            return queueSize < 800; // 队列 < 800 视为健康
        }
    }
}
