package org.flowengine.application.cqrs.invoker;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.application.cqrs.error.CommandResultCode;
import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.CannotCreateTransactionException;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.SQLTransientException;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;

/**
 * 命令处理器调用器
 * <p>
 * 职责：
 * <ul>
 *   <li><b>异常转译</b>：把 Handler 抛出的各种异常转译为标准 {@link ICommandResult}</li>
 *   <li><b>重试</b>：可配置重试策略（指数退避）</li>
 *   <li><b>超时</b>：Handler 超过配置时间后抛出超时异常</li>
 *   <li><b>熔断</b>：连续失败达到阈值时熔断（与 CircuitBreaker 拦截器协同）</li>
 * </ul>
 *
 * @author 陈伟华 
 * @since 2026-07-25
 */
@Slf4j
@Component
public class CommandHandlerInvoker {

    private final CqrsProperties properties;

    public CommandHandlerInvoker(CqrsProperties properties) {
        this.properties = properties;
    }

    /**
     * 调用命令处理器（含异常转译 + 重试）
     *
     * @param command    命令对象
     * @param handler    处理函数
     * @param <R>        结果类型
     * @return 命令结果（永远非 null）
     */
    public <R extends ICommandResult> R invoke(ICommand command, Function<ICommand, R> handler) {
        CqrsProperties.RetryPolicy retry = properties.getRetry();
        int maxAttempts = retry.isEnabled() ? Math.max(1, retry.getMaxAttempts()) : 1;

        Throwable lastError = null;
        long backoffMs = retry.getInitialBackoffMs();

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                R result = handler.apply(command);

                // 检查业务结果是否可重试（业务失败一般不重试）
                if (result != null && !result.isSuccess()
                        && isRetryableError(result.getErrorCode()) && attempt < maxAttempts) {
                    log.warn("命令执行失败，尝试重试: attempt={}/{}, commandId={}, errorCode={}",
                            attempt, maxAttempts, command.getCommandId(), result.getErrorCode());
                    sleep(backoffMs);
                    backoffMs = Math.min(backoffMs * 2, retry.getMaxBackoffMs());
                    lastError = new RetryableBusinessException(result.getErrorCode(), result.getMessage());
                    continue;
                }

                // Handler 返回 null → 转为 CMD_NULL_RESULT 错误
                if (result == null) {
                    log.warn("Handler 返回 null: commandId={}, attempt={}",
                            command.getCommandId(), attempt);
                    return (R) CommandResult.fail(
                            CommandResultCode.CMD_NULL_RESULT.getCode(),
                            CommandResultCode.CMD_NULL_RESULT.getDefaultMessage());
                }

                return result;

            } catch (DuplicateKeyException e) {
                log.warn("数据库唯一约束冲突: commandId={}, message={}",
                        command.getCommandId(), e.getMessage());
                return translate(CommandResultCode.CMD_DUPLICATE_KEY, "数据库唯一约束冲突", e);

            } catch (OptimisticLockingFailureException e) {
                log.warn("乐观锁冲突: commandId={}, message={}",
                        command.getCommandId(), e.getMessage());
                return translate(CommandResultCode.CMD_DUPLICATE_KEY, "数据并发冲突，请刷新后重试", e);

            } catch (DataIntegrityViolationException e) {
                log.warn("数据完整性违反: commandId={}, message={}",
                        command.getCommandId(), e.getMessage());
                return translate(CommandResultCode.CMD_DUPLICATE_KEY, "数据约束违反", e);

            } catch (CannotCreateTransactionException e) {
                log.error("无法创建事务（连接池耗尽？）: commandId={}", command.getCommandId(), e);
                return translate(CommandResultCode.CMD_DATABASE_ERROR, "数据库连接失败", e);

            } catch (IllegalArgumentException e) {
                log.warn("命令参数非法: commandId={}, message={}",
                        command.getCommandId(), e.getMessage());
                return translate(CommandResultCode.CMD_INVALID_ARG, e.getMessage(), e);

            } catch (IllegalStateException e) {
                log.warn("命令业务状态异常: commandId={}, message={}",
                        command.getCommandId(), e.getMessage());
                return translate(CommandResultCode.CMD_BUSINESS_ERROR, e.getMessage(), e);

            } catch (RuntimeException e) {
                if (e.getCause() instanceof TimeoutException) {
                    log.error("命令执行超时（包装）: commandId={}", command.getCommandId(), e);
                    return translate(CommandResultCode.CMD_TIMEOUT, "操作超时", e);
                }

                lastError = e;
                if (attempt < maxAttempts && isRetryable(e)) {
                    log.warn("命令执行异常，尝试重试: attempt={}/{}, commandId={}, error={}",
                            attempt, maxAttempts, command.getCommandId(), e.getMessage());
                    sleep(backoffMs);
                    backoffMs = Math.min(backoffMs * 2, retry.getMaxBackoffMs());
                    continue;
                }

                log.error("命令系统异常: commandId={}, attempts={}",
                        command.getCommandId(), attempt, e);
                return translate(CommandResultCode.CMD_SYSTEM_ERROR, "系统异常，请稍后重试", e);

            } catch (Exception e) {
                log.error("命令未知异常: commandId={}", command.getCommandId(), e);
                return translate(CommandResultCode.CMD_SYSTEM_ERROR, "未知异常", e);

            } catch (Throwable t) {
                log.error("命令致命异常: commandId={}", command.getCommandId(), t);
                return translate(CommandResultCode.CMD_SYSTEM_ERROR, "致命异常", t);
            }
        }

        // 走完所有重试仍失败
        log.error("命令重试耗尽: commandId={}, attempts={}, lastError={}",
                command.getCommandId(), maxAttempts,
                lastError != null ? lastError.getMessage() : "unknown");
        return (R) CommandResult.fail(CommandResultCode.CMD_SYSTEM_ERROR.getCode(),
                "重试耗尽：" + (lastError != null ? lastError.getMessage() : "未知错误"));
    }

    // ==================== 内部方法 ====================

    /**
     * 转译为 CommandResult（指定错误码）
     * <p>
     * 注：原异常对象 e 已通过日志记录到 SLF4J，此处仅返回转译后的结果对象。
     * 如需保留异常堆栈到结果中，可调用方包装。
     */
    @SuppressWarnings("unchecked")
    private <R extends ICommandResult> R translate(CommandResultCode code, String message, Throwable e) {
        if (log.isDebugEnabled()) {
            log.debug("异常转译: code={}, message={}, cause={}", code.getCode(), message,
                    e != null ? e.getClass().getSimpleName() : "none");
        }
        return (R) CommandResult.fail(code.getCode(), message);
    }

    /**
     * 业务错误码是否可重试
     */
    private boolean isRetryableError(String errorCode) {
        if (errorCode == null) {
            return false;
        }
        CommandResultCode code = CommandResultCode.fromCode(errorCode);
        return code != null && code.isRetryable();
    }

    /**
     * 异常是否可重试
     * <p>
     * 递归检查 cause 链时设置最大深度，避免循环引用导致栈溢出
     */
    private boolean isRetryable(Throwable t) {
        return isRetryable(t, 0);
    }

    /**
     * 异常是否可重试（带深度限制）
     */
    private boolean isRetryable(Throwable t, int depth) {
        // 防止循环引用导致栈溢出
        if (depth > 10 || t == null) {
            return false;
        }
        if (t instanceof java.net.SocketTimeoutException
                || t instanceof java.io.IOException
                || t instanceof TimeoutException
                || t instanceof SQLTransientException
                || t instanceof org.springframework.dao.TransientDataAccessException
                || t instanceof org.springframework.dao.RecoverableDataAccessException) {
            return true;
        }
        Throwable cause = t.getCause();
        if (cause != null && cause != t) {
            return isRetryable(cause, depth + 1);
        }
        return false;
    }

    /**
     * 退避
     */
    private void sleep(long ms) {
        if (ms <= 0) return;
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("重试退避被中断");
        }
    }

    /**
     * 业务异常标识（用于触发重试）
     */
    private static class RetryableBusinessException extends RuntimeException {
        private final String errorCode;

        RetryableBusinessException(String errorCode, String message) {
            super(message);
            this.errorCode = errorCode;
        }

        public String getErrorCode() {
            return errorCode;
        }
    }
}
