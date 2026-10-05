package org.flowengine.application.cqrs.executor;

import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * ScheduledCommandExecutor 单元测试
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@DisplayName("ScheduledCommandExecutor 测试")
@Tag("dev")
@Tag("local")
class ScheduledCommandExecutorTest {

    @Test
    @DisplayName("schedule 后任务入队")
    void schedule_addsTaskToQueue() {
        AsyncCommandExecutor async = new AsyncCommandExecutor(new CqrsProperties());
        ScheduledCommandExecutor scheduler = new ScheduledCommandExecutor(async);

        String taskId = scheduler.schedule(Duration.ofMinutes(5),
                cmd("c1"),
                c -> CommandResult.ok("scheduled"));

        assertThat(taskId).isNotNull().startsWith("scheduled-task-");
        assertThat(scheduler.getPendingCount()).isEqualTo(1);
        assertThat(scheduler.getScheduledCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("过期任务自动执行")
    void expiredTask_executes() throws InterruptedException {
        AsyncCommandExecutor async = new AsyncCommandExecutor(new CqrsProperties());
        ScheduledCommandExecutor scheduler = new ScheduledCommandExecutor(async);

        scheduler.schedule(Duration.ofMillis(50), cmd("c1"),
                c -> CommandResult.ok("executed"));

        // 等待 200ms 让任务过期
        Thread.sleep(200);

        assertThat(scheduler.getPendingCount()).isZero();
        assertThat(scheduler.getExecutedCount()).isGreaterThanOrEqualTo(1L);
    }

    private ICommand cmd(String id) {
        return new ICommand() {
            @Override
            public String getCommandId() { return id; }
        };
    }
}
