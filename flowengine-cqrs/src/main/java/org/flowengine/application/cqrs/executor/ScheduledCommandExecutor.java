package org.flowengine.application.cqrs.executor;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.DelayQueue;
import java.util.concurrent.Delayed;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

/**
 * 调度命令执行器
 * <p>
 * 支持延迟执行和定时执行命令。
 * <p>
 * 使用场景：
 * <ul>
 *   <li>订单超时自动关闭（30 分钟后）</li>
 *   <li>优惠券到期提醒</li>
 *   <li>定时任务触发</li>
 *   <li>可重试的延迟操作</li>
 * </ul>
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScheduledCommandExecutor {

    private final AsyncCommandExecutor asyncExecutor;

    /** 延迟队列 */
    private final DelayQueue<ScheduledTask> queue = new DelayQueue<>();

    /** 工作线程（轮询延迟队列） */
    private Thread workerThread;

    /** 启动标志 */
    private volatile boolean running = false;

    /** 已调度任务计数 */
    private final AtomicLong scheduledCount = new AtomicLong(0);

    /** 已执行任务计数 */
    private final AtomicLong executedCount = new AtomicLong(0);

    /**
     * 启动后台线程（懒加载）
     */
    public synchronized void ensureStarted() {
        if (running) return;
        running = true;
        workerThread = new Thread(this::runLoop, "cqrs-scheduler");
        workerThread.setDaemon(true);
        workerThread.start();
        log.info("ScheduledCommandExecutor 启动");
    }

    /**
     * 调度延迟执行
     *
     * @param delay      延迟时间
     * @param command    命令对象
     * @param dispatchFn dispatch 函数
     * @return 任务 ID
     */
    public String schedule(Duration delay, ICommand command,
                           Function<ICommand, ICommandResult> dispatchFn) {
        ensureStarted();
        ScheduledTask task = new ScheduledTask(
                Instant.now().plus(delay),
                command,
                dispatchFn,
                scheduledCount.incrementAndGet());
        queue.offer(task);
        log.info("调度命令: taskId={}, commandId={}, delay={}ms",
                task.getTaskId(), command.getCommandId(), delay.toMillis());
        return task.getTaskId();
    }

    /**
     * 调度在指定时间点执行
     */
    public String scheduleAt(Instant executeAt, ICommand command,
                              Function<ICommand, ICommandResult> dispatchFn) {
        return schedule(Duration.between(Instant.now(), executeAt), command, dispatchFn);
    }

/**
 * 工作循环
 * <p>
 * 注意：
 * <ul>
 *   <li>使用 {@code Thread.currentThread().isInterrupted()} 检查中断信号，保留 interrupted 状态</li>
 *   <li>{@link #shutdown()} 设置 {@code running=false} + {@code interrupt()} 双保险</li>
 *   <li>异常被捕获但不中断循环，保证单个任务失败不影响整个调度器</li>
 * </ul>
 */
private void runLoop() {
    log.info("ScheduledCommandExecutor 工作循环启动");
    while (running) {
        try {
            ScheduledTask task = queue.poll(100, TimeUnit.MILLISECONDS);
            if (task != null) {
                try {
                    log.debug("执行调度任务: taskId={}, commandId={}",
                            task.getTaskId(), task.command.getCommandId());
                    asyncExecutor.executeAsync(task.command, task.dispatchFn);
                    executedCount.incrementAndGet();
                } catch (Exception e) {
                    log.error("调度任务执行失败: taskId={}", task.getTaskId(), e);
                }
            }
        } catch (InterruptedException e) {
            // 收到 shutdown 信号
            Thread.currentThread().interrupt();
            log.info("调度器收到中断信号，准备退出");
            break;
        } catch (Exception e) {
            log.error("调度循环异常，继续运行", e);
            // 不要因为单个异常杀掉整个调度器
        }
    }
    log.info("ScheduledCommandExecutor 退出");
}

/**
 * 关闭调度器
 */
@PreDestroy
public synchronized void shutdown() {
    running = false;
    if (workerThread != null) {
        workerThread.interrupt();
    }
    // 清空队列避免内存泄漏
    queue.clear();
    log.info("ScheduledCommandExecutor 关闭中, 已调度={}, 已执行={}",
            scheduledCount.get(), executedCount.get());
}

/**
 * 获取队列中待执行任务数
 */
public int getPendingCount() {
    return queue.size();
}

/**
 * 获取已调度/已执行统计
 */
public long getScheduledCount() { return scheduledCount.get(); }
public long getExecutedCount() { return executedCount.get(); }

    /**
     * 延迟任务
     */
    static class ScheduledTask implements Delayed {
        private final Instant executeAt;
        private final ICommand command;
        private final Function<ICommand, ICommandResult> dispatchFn;
        private final long taskId;

        ScheduledTask(Instant executeAt, ICommand command,
                      Function<ICommand, ICommandResult> dispatchFn, long taskId) {
            this.executeAt = executeAt;
            this.command = command;
            this.dispatchFn = dispatchFn;
            this.taskId = taskId;
        }

        public String getTaskId() {
            return "scheduled-task-" + taskId;
        }

        @Override
        public long getDelay(TimeUnit unit) {
            long millis = Duration.between(Instant.now(), executeAt).toMillis();
            return unit.convert(millis, TimeUnit.MILLISECONDS);
        }

        @Override
        public int compareTo(Delayed other) {
            return Long.compare(this.getDelay(TimeUnit.MILLISECONDS),
                    other.getDelay(TimeUnit.MILLISECONDS));
        }
    }
}
