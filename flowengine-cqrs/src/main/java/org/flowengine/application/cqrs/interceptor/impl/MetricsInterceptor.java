package org.flowengine.application.cqrs.interceptor.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.application.cqrs.error.CommandResultCode;
import org.flowengine.application.cqrs.interceptor.CqrsInterceptor;
import org.flowengine.application.cqrs.metrics.CqrsMetrics;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.flowengine.domain.cqrs.query.IQuery;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * 指标收集拦截器
 * <p>
 * 职责：
 * <ul>
 *   <li>preHandle：标记开始时间，记录开始指标</li>
 *   <li>postHandle：记录完成指标（含耗时、错误码分布）</li>
 *   <li>afterCompletion：异常时也记录完成指标</li>
 * </ul>
 *
 * @author 陈伟华
 * @since 2026-07-25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MetricsInterceptor implements CqrsInterceptor {

    /** 在 MDC/SLF4J 中存开始时间 */
    private static final String START_TIME_KEY = "cqrs_start_time_ns";

    private final CqrsMetrics metrics;

    @Override
    public int getOrder() {
        return Integer.MIN_VALUE + 200; // 在 LoggingInterceptor 之后
    }

    @Override
    public String getName() {
        return "MetricsInterceptor";
    }

    @Override
    public String getDescription() {
        return "收集命令/查询执行指标（次数、耗时、错误码分布）";
    }

    @Override
    public <R extends ICommandResult> void preHandle(DispatchContext ctx, ICommand command) {
        ctx.setAttribute(START_TIME_KEY, System.nanoTime());
        metrics.recordCommandStart(ctx.getCommandType());
    }

@Override
public <R extends ICommandResult> void postHandle(DispatchContext ctx, ICommand command, R result) {
    long elapsedMs = elapsedMs(ctx);
    boolean success = result != null && result.isSuccess();
    // 优先用业务返回的错误码；如果结果为 null 才用统一标识
    String errorCode = success ? null
            : (result != null && result.getErrorCode() != null
                    ? result.getErrorCode()
                    : CommandResultCode.CMD_NULL_RESULT.getCode());
    metrics.recordCompletion(ctx.getCommandType(), success, elapsedMs, errorCode);
}

@Override
public void afterCompletion(DispatchContext ctx, ICommand command, Throwable ex) {
    // 异常情况下 postHandle 未被调用，补一次完成记录
    if (ex != null) {
        long elapsedMs = elapsedMs(ctx);
        metrics.recordCompletion(ctx.getCommandType(), false, elapsedMs,
                CommandResultCode.CMD_SYSTEM_ERROR.getCode());
    }
    ctx.removeAttribute(START_TIME_KEY);
}

    // ==================== 查询 ====================

    @Override
    public void preQueryHandle(DispatchContext ctx, IQuery query) {
        ctx.setAttribute(START_TIME_KEY, System.nanoTime());
        metrics.recordQueryStart(ctx.getCommandType());
    }

@Override
public <R> void postQueryHandle(DispatchContext ctx, IQuery query, R result) {
    long elapsedMs = elapsedMs(ctx);
    boolean success = result != null;
    metrics.recordCompletion(ctx.getCommandType(), success, elapsedMs,
            success ? null : CommandResultCode.QUERY_NULL.getCode());
}

@Override
public void afterQueryCompletion(DispatchContext ctx, IQuery query, Throwable ex) {
    if (ex != null) {
        long elapsedMs = elapsedMs(ctx);
        metrics.recordCompletion(ctx.getCommandType(), false, elapsedMs,
                CommandResultCode.CMD_SYSTEM_ERROR.getCode());
    }
    ctx.removeAttribute(START_TIME_KEY);
}

    private long elapsedMs(DispatchContext ctx) {
        Long startNs = ctx.getAttribute(START_TIME_KEY);
        if (startNs == null) {
            return 0L;
        }
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs);
    }
}
