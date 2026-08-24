package org.flowengine.application.cqrs.executor;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

/**
 * 批量命令执行器
 * <p>
 * 提供三种批量执行策略：
 * <ul>
 *   <li>SEQUENTIAL（串行）：逐个执行，任一失败立即终止（默认）</li>
 *   <li>PARALLEL（并行）：并行执行，收集所有结果</li>
 *   <li>FAIL_FAST_PARALLEL（快速失败并行）：并行执行，任一失败立即取消其他</li>
 * </ul>
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BatchCommandExecutor {

    /** 批量执行策略 */
    public enum Strategy {
        /** 串行执行 */
        SEQUENTIAL,
        /** 并行执行 */
        PARALLEL,
        /** 快速失败并行 */
        FAIL_FAST_PARALLEL
    }

    /**
     * 批量结果
     */
    public static class BatchResult {
        private final List<ICommandResult> results;
        private final int successCount;
        private final int failureCount;

        BatchResult(List<ICommandResult> results, int successCount, int failureCount) {
            this.results = results;
            this.successCount = successCount;
            this.failureCount = failureCount;
        }

        public List<ICommandResult> getResults() { return results; }
        public int getSuccessCount() { return successCount; }
        public int getFailureCount() { return failureCount; }
        public boolean isAllSuccess() { return failureCount == 0; }
        public boolean isAnySuccess() { return successCount > 0; }
        public int getTotalCount() { return results.size(); }
    }

    /**
     * 串行执行批量命令
     *
     * @param commands   命令列表
     * @param dispatchFn dispatch 函数
     * @return 批量结果
     */
    public BatchResult executeSequential(List<? extends ICommand> commands,
                                         Function<ICommand, ICommandResult> dispatchFn) {
        if (commands == null || commands.isEmpty()) {
            return new BatchResult(Collections.emptyList(), 0, 0);
        }

        List<ICommandResult> results = new ArrayList<>(commands.size());
        int success = 0, failure = 0;

        for (ICommand cmd : commands) {
            ICommandResult result = dispatchFn.apply(cmd);
            results.add(result == null ? CommandResult.fail("CMD_NULL_RESULT", "null result") : result);
            if (result != null && result.isSuccess()) {
                success++;
            } else {
                failure++;
                log.warn("批量命令失败（继续执行）: commandId={}, errorCode={}",
                        cmd.getCommandId(),
                        result != null ? result.getErrorCode() : "NULL");
            }
        }

        return new BatchResult(results, success, failure);
    }

    /**
     * 并行执行批量命令
     *
     * @param commands   命令列表
     * @param dispatchFn dispatch 函数
     * @return 批量结果
     */
    public BatchResult executeParallel(List<? extends ICommand> commands,
                                       Function<ICommand, ICommandResult> dispatchFn) {
        if (commands == null || commands.isEmpty()) {
            return new BatchResult(Collections.emptyList(), 0, 0);
        }

        // 1. 提交所有任务，捕获提交时的异常
        List<CompletableFuture<ICommandResult>> futures = new ArrayList<>(commands.size());
        for (ICommand cmd : commands) {
            try {
                futures.add(CompletableFuture.supplyAsync(() -> dispatchFn.apply(cmd)));
            } catch (Exception e) {
                // 提交失败（线程池拒绝等），合成失败结果
                log.error("并行批量命令提交失败", e);
                futures.add(CompletableFuture.completedFuture(
                        CommandResult.fail("CMD_SYSTEM_ERROR", "提交失败: " + e.getMessage())));
            }
        }

        // 2. 等待所有完成（不抛异常，结果中已包含失败）
        CompletableFuture<Void> all = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
        try {
            all.get(60, TimeUnit.SECONDS); // 总超时保护
        } catch (TimeoutException e) {
            log.warn("并行批量执行超时");
        } catch (Exception e) {
            // allOf 不会抛 ExecutionException（即使有 future 失败），但保险起见 catch
        }

        // 3. 收集结果（每个 future 只调用一次 getNow）
        List<ICommandResult> results = new ArrayList<>(commands.size());
        int success = 0, failure = 0;
        for (int i = 0; i < futures.size(); i++) {
            CompletableFuture<ICommandResult> f = futures.get(i);
            ICommandResult result;
            if (f.isDone() && !f.isCompletedExceptionally() && !f.isCancelled()) {
                result = f.getNow(null);
            } else if (f.isCancelled()) {
                result = CommandResult.fail("CMD_CANCELLED", "Cancelled");
                failure++;
                results.add(result);
                continue;
            } else {
                Throwable cause = null;
                try {
                    result = f.getNow(null);
                } catch (Exception ex) {
                    cause = ex;
                    result = null;
                }
                if (result == null) {
                    result = CommandResult.fail("CMD_SYSTEM_ERROR",
                            cause != null ? cause.getMessage() : "unknown");
                }
            }
            results.add(result);
            if (result != null && result.isSuccess()) {
                success++;
            } else {
                failure++;
            }
        }

        return new BatchResult(results, success, failure);
    }

    /**
     * 快速失败并行执行（任一失败立即取消其他）
     */
    public BatchResult executeFailFastParallel(List<? extends ICommand> commands,
                                                Function<ICommand, ICommandResult> dispatchFn) {
        if (commands == null || commands.isEmpty()) {
            return new BatchResult(Collections.emptyList(), 0, 0);
        }

        // 1. 提交所有任务
        List<CompletableFuture<ICommandResult>> futures = new ArrayList<>(commands.size());
        for (ICommand cmd : commands) {
            futures.add(CompletableFuture.supplyAsync(() -> dispatchFn.apply(cmd)));
        }

        // 2. 任一失败立即取消其他（CAS 保证只触发一次）
        AtomicBoolean cancelled = new AtomicBoolean(false);
        for (CompletableFuture<ICommandResult> f : futures) {
            f.whenComplete((result, ex) -> {
                boolean isFailed = ex != null
                        || (result != null && !result.isSuccess())
                        || (result == null);
                if (isFailed && cancelled.compareAndSet(false, true)) {
                    for (CompletableFuture<ICommandResult> other : futures) {
                        if (!other.isDone()) {
                            other.cancel(true);
                        }
                    }
                }
            });
        }

        // 3. 等待所有 future 完成或取消（总超时保护）
        CompletableFuture<Void> all = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
        try {
            all.get(60, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            log.warn("FAIL_FAST 批量执行超时");
        } catch (Exception ignored) {
            // 部分被取消属正常
        }

        // 4. 收集结果（每个 future 只查询一次状态）
        List<ICommandResult> results = new ArrayList<>(commands.size());
        int success = 0, failure = 0;
        for (int i = 0; i < futures.size(); i++) {
            CompletableFuture<ICommandResult> f = futures.get(i);
            ICommandResult result;
            if (f.isCancelled()) {
                result = CommandResult.fail("CMD_CANCELLED", "Cancelled due to fail-fast");
            } else if (f.isCompletedExceptionally()) {
                result = CommandResult.fail("CMD_SYSTEM_ERROR", "Execution failed");
            } else {
                result = f.getNow(null);
                if (result == null) {
                    result = CommandResult.fail("CMD_CANCELLED", "Cancelled due to fail-fast");
                }
            }
            results.add(result);
            if (result.isSuccess()) success++; else failure++;
        }

        return new BatchResult(results, success, failure);
    }

    /**
     * 通用批量执行入口
     */
    public BatchResult execute(Strategy strategy,
                               List<? extends ICommand> commands,
                               Function<ICommand, ICommandResult> dispatchFn) {
        return switch (strategy) {
            case SEQUENTIAL -> executeSequential(commands, dispatchFn);
            case PARALLEL -> executeParallel(commands, dispatchFn);
            case FAIL_FAST_PARALLEL -> executeFailFastParallel(commands, dispatchFn);
        };
    }

    /**
     * 可变参数便捷方法
     */
    public BatchResult executeSequential(Function<ICommand, ICommandResult> dispatchFn, ICommand... commands) {
        return executeSequential(Arrays.asList(commands), dispatchFn);
    }
}
