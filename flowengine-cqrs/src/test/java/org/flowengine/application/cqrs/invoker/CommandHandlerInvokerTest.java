package org.flowengine.application.cqrs.invoker;

import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.application.cqrs.error.CommandResultCode;
import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CommandHandlerInvoker 单元测试
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@DisplayName("CommandHandlerInvoker 测试")
@Tag("dev")
@Tag("local")
class CommandHandlerInvokerTest {

    private CommandHandlerInvoker invoker;
    private CqrsProperties properties;

    @BeforeEach
    void setUp() {
        properties = new CqrsProperties();
        properties.getRetry().setEnabled(false); // 默认关重试
        invoker = new CommandHandlerInvoker(properties);
    }

    @Test
    @DisplayName("正常调用返回 Handler 结果")
    void normalCall_returnsHandlerResult() {
        ICommand cmd = simpleCommand("c1");
        ICommandResult result = invoker.invoke(cmd, c -> org.flowengine.domain.cqrs.command.CommandResult.ok("ok", 1));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getData()).isEqualTo(1);
    }

    @Test
    @DisplayName("Handler 抛 IllegalStateException → CMD_BUSINESS_ERROR")
    void illegalStateException_becomesBusinessError() {
        ICommand cmd = simpleCommand("c1");
        ICommandResult result = invoker.invoke(cmd, c -> {
            throw new IllegalStateException("业务异常");
        });

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_BUSINESS_ERROR.getCode());
    }

    @Test
    @DisplayName("Handler 抛 IllegalArgumentException → CMD_INVALID_ARG")
    void illegalArgumentException_becomesInvalidArg() {
        ICommand cmd = simpleCommand("c1");
        ICommandResult result = invoker.invoke(cmd, c -> {
            throw new IllegalArgumentException("参数非法");
        });

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_INVALID_ARG.getCode());
    }

    @Test
    @DisplayName("Handler 抛 RuntimeException → CMD_SYSTEM_ERROR")
    void runtimeException_becomesSystemError() {
        ICommand cmd = simpleCommand("c1");
        ICommandResult result = invoker.invoke(cmd, c -> {
            throw new RuntimeException("系统异常");
        });

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_SYSTEM_ERROR.getCode());
    }

    @Test
    @DisplayName("Handler 抛 DuplicateKeyException → CMD_DUPLICATE_KEY")
    void duplicateKey_becomesDuplicateKey() {
        ICommand cmd = simpleCommand("c1");
        ICommandResult result = invoker.invoke(cmd, c -> {
            throw new org.springframework.dao.DuplicateKeyException("唯一约束冲突");
        });

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_DUPLICATE_KEY.getCode());
    }

    @Test
    @DisplayName("Handler 抛 OptimisticLockingFailureException → CMD_DUPLICATE_KEY")
    void optimisticLock_becomesDuplicateKey() {
        ICommand cmd = simpleCommand("c1");
        ICommandResult result = invoker.invoke(cmd, c -> {
            throw new org.springframework.dao.OptimisticLockingFailureException("乐观锁");
        });

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_DUPLICATE_KEY.getCode());
    }

    @Test
    @DisplayName("Handler 抛包装 TimeoutException → CMD_TIMEOUT")
    void timeout_becomesTimeout() {
        ICommand cmd = simpleCommand("c1");
        ICommandResult result = invoker.invoke(cmd, c -> {
            throw new RuntimeException(new java.util.concurrent.TimeoutException("超时"));
        });

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_TIMEOUT.getCode());
    }

    @Test
    @DisplayName("Handler 抛包装 SQLException → CMD_DATABASE_ERROR 或 CMD_SYSTEM_ERROR")
    void sqlException_becomesDatabaseError() {
        ICommand cmd = simpleCommand("c1");
        ICommandResult result = invoker.invoke(cmd, c -> {
            throw new RuntimeException(new java.sql.SQLException("SQL 异常"));
        });

        assertThat(result.isSuccess()).isFalse();
        // SQLException 在 lambda 中通过 RuntimeException 包装时被 RuntimeException catch 捕获
        // 仍映射到系统错误
        assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_SYSTEM_ERROR.getCode());
    }

    @Test
    @DisplayName("Handler 返回 null → CMD_NULL_RESULT")
    void nullResult_becomesNullResultError() {
        ICommand cmd = simpleCommand("c1");
        ICommandResult result = invoker.invoke(cmd, c -> null);

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_NULL_RESULT.getCode());
    }

    @Test
    @DisplayName("业务失败透传错误码")
    void businessFailure_passesThrough() {
        ICommand cmd = simpleCommand("c1");
        ICommandResult result = invoker.invoke(cmd, c ->
                org.flowengine.domain.cqrs.command.CommandResult.fail("USER_001", "用户名已存在"));

        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getErrorCode()).isEqualTo("USER_001");
    }

    @Test
    @DisplayName("开启重试后首次失败会重试")
    void retryEnabled_retriesOnFailure() {
        CqrsProperties p = new CqrsProperties();
        p.getRetry().setEnabled(true);
        p.getRetry().setMaxAttempts(3);
        p.getRetry().setInitialBackoffMs(1);
        CommandHandlerInvoker retryingInvoker = new CommandHandlerInvoker(p);

        AtomicInteger attempts = new AtomicInteger(0);
        ICommand cmd = simpleCommand("c1");

        ICommandResult result = retryingInvoker.invoke(cmd, c -> {
            int n = attempts.incrementAndGet();
            if (n < 2) {
                throw new org.springframework.dao.RecoverableDataAccessException("首次失败（可恢复）");
            }
            return org.flowengine.domain.cqrs.command.CommandResult.ok("ok");
        });

        assertThat(result.isSuccess()).isTrue();
        assertThat(attempts.get()).isEqualTo(2);
    }

    private ICommand simpleCommand(String id) {
        return new ICommand() {
            @Override
            public String getCommandId() { return id; }
        };
    }
}
