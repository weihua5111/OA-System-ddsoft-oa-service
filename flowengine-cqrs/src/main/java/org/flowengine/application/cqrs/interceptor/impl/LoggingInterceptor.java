package org.flowengine.application.cqrs.interceptor.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.application.cqrs.interceptor.CqrsInterceptor;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.flowengine.domain.cqrs.query.IQuery;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 日志拦截器
 * <p>
 * 职责：
 * <ol>
 *   <li>在 preHandle 把 {@link DispatchContext} 注入 SLF4J MDC</li>
 *   <li>在 afterCompletion 清理 MDC</li>
 *   <li>在 postHandle 输出结构化日志</li>
 * </ol>
 *
 * @author 陈伟华
 * @since 2026-07-25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoggingInterceptor implements CqrsInterceptor {

    @Override
    public int getOrder() {
        return Integer.MIN_VALUE + 100; // 最先执行
    }

    @Override
    public String getName() {
        return "LoggingInterceptor";
    }

    @Override
    public String getDescription() {
        return "MDC 注入与结构化日志";
    }

    @Override
    public <R extends ICommandResult> void preHandle(DispatchContext ctx, ICommand command) {
        // 注入 MDC
        Map<String, String> mdc = ctx.toMdcMap();
        mdc.forEach(MDC::put);
        log.debug(">> 进入命令分发: commandType={}, commandId={}, traceId={}",
                ctx.getCommandType(), ctx.getCommandId(), ctx.getTraceId());
    }

    @Override
    public <R extends ICommandResult> void postHandle(DispatchContext ctx, ICommand command, R result) {
        if (result == null) {
            log.warn("<< 命令执行返回 null: commandType={}, commandId={}",
                    ctx.getCommandType(), ctx.getCommandId());
            return;
        }

        ctx.markEnd();
        if (result.isSuccess()) {
            log.info("<< 命令执行成功: commandType={}, commandId={}, elapsed={}ms",
                    ctx.getCommandType(), ctx.getCommandId(), ctx.getElapsedMs());
        } else {
            log.warn("<< 命令执行失败: commandType={}, commandId={}, errorCode={}, message={}, elapsed={}ms",
                    ctx.getCommandType(), ctx.getCommandId(),
                    result.getErrorCode(), result.getMessage(), ctx.getElapsedMs());
        }
    }

    @Override
    public void afterCompletion(DispatchContext ctx, ICommand command, Throwable ex) {
        // 清理 MDC（仅清理我们注入的字段，避免影响其他模块）
        MDC.remove("traceId");
        MDC.remove("spanId");
        MDC.remove("commandId");
        MDC.remove("commandType");
        MDC.remove("tenantId");
        MDC.remove("userId");
        MDC.remove("sourceType");
    }

    // ==================== 查询 ====================

    @Override
    public void preQueryHandle(DispatchContext ctx, IQuery query) {
        Map<String, String> mdc = ctx.toMdcMap();
        mdc.forEach(MDC::put);
        log.debug(">> 进入查询分发: queryType={}, traceId={}", ctx.getCommandType(), ctx.getTraceId());
    }

    @Override
    public <R> void postQueryHandle(DispatchContext ctx, IQuery query, R result) {
        ctx.markEnd();
        log.info("<< 查询执行完成: queryType={}, elapsed={}ms",
                ctx.getCommandType(), ctx.getElapsedMs());
    }

    @Override
    public void afterQueryCompletion(DispatchContext ctx, IQuery query, Throwable ex) {
        MDC.remove("traceId");
        MDC.remove("spanId");
        MDC.remove("commandId");
        MDC.remove("commandType");
        MDC.remove("tenantId");
        MDC.remove("userId");
        MDC.remove("sourceType");
    }
}
