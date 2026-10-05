package org.flowengine.application.cqrs.executor;

import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * AsyncCommandExecutor 单元测试
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@DisplayName("AsyncCommandExecutor 测试")
@Tag("dev")
@Tag("local")
class AsyncCommandExecutorTest {

    private AsyncCommandExecutor executor;
    private CqrsProperties properties;

    @BeforeEach
    void setUp() {
        properties = new CqrsProperties();
        properties.setAsyncEnabled(true);
        executor = new AsyncCommandExecutor(properties);
    }

    @Test
    @DisplayName("异步执行成功")
    void executeAsync_success() throws Exception {
        ICommand cmd = simpleCommand("c1");
        CompletableFuture<ICommandResult> future = executor.executeAsync(
                cmd, c -> CommandResult.ok("ok:" + c.getCommandId()));

        ICommandResult result = future.get();

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getMessage()).isEqualTo("ok:c1");
    }

    @Test
    @DisplayName("异步执行异常 → 转为失败结果")
    void executeAsync_exceptionBecomesFailure() throws Exception {
        ICommand cmd = simpleCommand("c1");
        CompletableFuture<ICommandResult> future = executor.executeAsync(cmd, c -> {
            throw new RuntimeException("async error");
        });

        ICommandResult result = future.get();

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo("CMD_SYSTEM_ERROR");
    }

    @Test
    @DisplayName("并发执行 100 个命令全部成功")
    void parallelExecute_allSucceed() throws Exception {
        int n = 100;
        CompletableFuture<?>[] futures = new CompletableFuture[n];
        for (int i = 0; i < n; i++) {
            String id = "cmd-" + i;
            futures[i] = executor.executeAsync(simpleCommand(id),
                    c -> CommandResult.ok("ok:" + c.getCommandId()));
        }

        CompletableFuture.allOf(futures).get();

        for (CompletableFuture<?> f : futures) {
            assertThat(((ICommandResult) f.get()).isSuccess()).isTrue();
        }
    }

    @Test
    @DisplayName("健康度报告活跃数和队列数")
    void health_reportsActiveAndQueue() {
        // 触发懒加载
        executor.executeAsync(simpleCommand("warmup"), c -> CommandResult.ok("warmup"));

        AsyncCommandExecutor.ExecutorHealth health = executor.health();

        assertThat(health.corePoolSize()).isGreaterThan(0);
        assertThat(health.maxPoolSize()).isGreaterThanOrEqualTo(health.corePoolSize());
        assertThat(health.isHealthy()).isTrue();
    }

    private ICommand simpleCommand(String id) {
        return new ICommand() {
            @Override
            public String getCommandId() { return id; }
        };
    }
}
