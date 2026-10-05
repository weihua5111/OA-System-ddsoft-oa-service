package org.flowengine.application.cqrs.executor;

import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BatchCommandExecutor 单元测试
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@DisplayName("BatchCommandExecutor 测试")
@Tag("dev")
@Tag("local")
class BatchCommandExecutorTest {

    private final BatchCommandExecutor executor = new BatchCommandExecutor();

    @Test
    @DisplayName("executeSequential：全部成功")
    void sequential_allSuccess() {
        List<ICommand> commands = Arrays.asList(cmd("c1"), cmd("c2"), cmd("c3"));
        Function<ICommand, ICommandResult> dispatch = c -> CommandResult.ok("ok:" + c.getCommandId());

        BatchCommandExecutor.BatchResult result = executor.executeSequential(commands, dispatch);

        assertThat(result.getTotalCount()).isEqualTo(3);
        assertThat(result.getSuccessCount()).isEqualTo(3);
        assertThat(result.getFailureCount()).isZero();
        assertThat(result.isAllSuccess()).isTrue();
    }

    @Test
    @DisplayName("executeSequential：部分失败（继续执行）")
    void sequential_partialFailure() {
        List<ICommand> commands = Arrays.asList(cmd("c1"), cmd("c2"), cmd("c3"));
        Function<ICommand, ICommandResult> dispatch = c -> {
            if (c.getCommandId().equals("c2")) {
                return CommandResult.fail("ERR", "failed");
            }
            return CommandResult.ok("ok");
        };

        BatchCommandExecutor.BatchResult result = executor.executeSequential(commands, dispatch);

        assertThat(result.getSuccessCount()).isEqualTo(2);
        assertThat(result.getFailureCount()).isEqualTo(1);
        assertThat(result.isAnySuccess()).isTrue();
        assertThat(result.isAllSuccess()).isFalse();
    }

    @Test
    @DisplayName("executeSequential：空列表返回零结果")
    void sequential_empty_returnsZero() {
        BatchCommandExecutor.BatchResult result = executor.executeSequential(
                Collections.emptyList(), c -> CommandResult.ok());

        assertThat(result.getTotalCount()).isZero();
        assertThat(result.getSuccessCount()).isZero();
    }

    @Test
    @DisplayName("executeParallel：并行处理，结果数等于命令数")
    void parallel_returnsAllResults() {
        List<ICommand> commands = Arrays.asList(cmd("c1"), cmd("c2"), cmd("c3"));
        Function<ICommand, ICommandResult> dispatch = c -> CommandResult.ok("ok:" + c.getCommandId());

        BatchCommandExecutor.BatchResult result = executor.executeParallel(commands, dispatch);

        assertThat(result.getTotalCount()).isEqualTo(3);
        assertThat(result.getSuccessCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("executeParallel：异常被捕获并转为失败")
    void parallel_exceptionBecomesFailure() {
        List<ICommand> commands = Arrays.asList(cmd("c1"), cmd("c2"));
        Function<ICommand, ICommandResult> dispatch = c -> {
            if (c.getCommandId().equals("c2")) {
                throw new RuntimeException("异常");
            }
            return CommandResult.ok("ok");
        };

        BatchCommandExecutor.BatchResult result = executor.executeParallel(commands, dispatch);

        assertThat(result.getFailureCount()).isEqualTo(1);
        assertThat(result.getSuccessCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("executeFailFastParallel：任一失败取消其他")
    void failFast_cancelsOthers() {
        List<ICommand> commands = Arrays.asList(cmd("c1"), cmd("c2"), cmd("c3"));
        Function<ICommand, ICommandResult> dispatch = c -> {
            if (c.getCommandId().equals("c2")) {
                return CommandResult.fail("ERR", "failed");
            }
            // 其他命令模拟慢操作
            try { Thread.sleep(500); } catch (InterruptedException ignored) {}
            return CommandResult.ok("ok");
        };

        BatchCommandExecutor.BatchResult result = executor.executeFailFastParallel(commands, dispatch);

        // 至少 c2 失败
        assertThat(result.getFailureCount()).isGreaterThanOrEqualTo(1);
        assertThat(result.getTotalCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("execute(Strategy.SEQUENTIAL) 路由正确")
    void execute_strategy_routesCorrectly() {
        List<ICommand> commands = Arrays.asList(cmd("c1"));
        Function<ICommand, ICommandResult> dispatch = c -> CommandResult.ok();

        BatchCommandExecutor.BatchResult seq = executor.execute(
                BatchCommandExecutor.Strategy.SEQUENTIAL, commands, dispatch);
        BatchCommandExecutor.BatchResult par = executor.execute(
                BatchCommandExecutor.Strategy.PARALLEL, commands, dispatch);

        assertThat(seq.getTotalCount()).isEqualTo(1);
        assertThat(par.getTotalCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("executeParallel null 列表返回零结果")
    void parallel_null_returnsZero() {
        BatchCommandExecutor.BatchResult result = executor.executeParallel(
                null, c -> CommandResult.ok());
        assertThat(result.getTotalCount()).isZero();
        assertThat(result.getSuccessCount()).isZero();
    }

    @Test
    @DisplayName("executeSequential null 结果转为失败")
    void sequential_nullResult_becomesFailure() {
        List<ICommand> commands = Arrays.asList(cmd("c1"));
        Function<ICommand, ICommandResult> dispatch = c -> null;

        BatchCommandExecutor.BatchResult result = executor.executeSequential(commands, dispatch);

        assertThat(result.getFailureCount()).isEqualTo(1);
        assertThat(result.getResults().get(0).getErrorCode()).isEqualTo("CMD_NULL_RESULT");
    }

    @Test
    @DisplayName("executeFailFastParallel 全成功时所有 future 正常完成")
    void failFast_allSuccess() {
        List<ICommand> commands = Arrays.asList(cmd("c1"), cmd("c2"), cmd("c3"));
        Function<ICommand, ICommandResult> dispatch = c -> CommandResult.ok("ok:" + c.getCommandId());

        BatchCommandExecutor.BatchResult result = executor.executeFailFastParallel(commands, dispatch);

        assertThat(result.isAllSuccess()).isTrue();
        assertThat(result.getSuccessCount()).isEqualTo(3);
    }

    @Test
    @DisplayName("executeFailFastParallel 命令被 cancel 时正确处理")
    void failFast_cancelledCommandsHandled() {
        List<ICommand> commands = Arrays.asList(cmd("c1"), cmd("c2"), cmd("c3"));
        Function<ICommand, ICommandResult> dispatch = c -> {
            // c2 立即失败，其他等待较久被取消
            if (c.getCommandId().equals("c2")) {
                return CommandResult.fail("ERR", "fail");
            }
            try { Thread.sleep(300); } catch (InterruptedException ignored) {}
            return CommandResult.ok("ok:" + c.getCommandId());
        };

        BatchCommandExecutor.BatchResult result = executor.executeFailFastParallel(commands, dispatch);

        assertThat(result.getTotalCount()).isEqualTo(3);
        // 至少有 c2 失败
        boolean hasFailure = false;
        for (ICommandResult r : result.getResults()) {
            if (r != null && !r.isSuccess()) {
                hasFailure = true;
                break;
            }
        }
        assertThat(hasFailure).isTrue();
    }

    private ICommand cmd(String id) {
        return new ICommand() {
            @Override
            public String getCommandId() { return id; }
        };
    }
}
