package org.flowengine.application.cqrs.interceptor.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.cqrs.audit.CqrsAuditLogger;
import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.application.cqrs.interceptor.CqrsInterceptor;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.springframework.stereotype.Component;

/**
 * 审计拦截器
 * <p>
 * 在命令执行完成后写入审计日志（无论成功失败）。
 * <p>
 * 注意：审计失败不影响业务（异常被内部捕获）。
 *
 * @author 陈伟华
 * @since 2026-07-25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditInterceptor implements CqrsInterceptor {

    /** 标记已审计（避免 postHandle 与 afterCompletion 重复记录） */
    public static final String AUDITED_KEY = "cqrs.audit.recorded";

    private final CqrsAuditLogger auditLogger;

    @Override
    public int getOrder() {
        return Integer.MAX_VALUE - 100; // 较后执行（拿到所有上下文）
    }

    @Override
    public String getName() {
        return "AuditInterceptor";
    }

    @Override
    public String getDescription() {
        return "命令执行审计（traceId/commandId/租户/操作人）";
    }

    @Override
    public boolean applyToQuery() {
        return false; // 查询不审计（读操作一般不需要审计）
    }

    @Override
    public <R extends ICommandResult> void postHandle(DispatchContext ctx, ICommand command, R result) {
        // 标记已审计，避免 afterCompletion 重复记录
        ctx.setAttribute(AUDITED_KEY, Boolean.TRUE);
        try {
            auditLogger.record(ctx, command, result);
        } catch (Exception e) {
            log.warn("审计记录失败，不影响主流程", e);
        }
    }

    @Override
    public void afterCompletion(DispatchContext ctx, ICommand command, Throwable ex) {
        // 异常路径兜底：postHandle 未被调用时，afterCompletion 也要审计
        Boolean audited = ctx.getAttribute(AUDITED_KEY);
        if (Boolean.TRUE.equals(audited)) {
            return;
        }
        try {
            // 把异常转译为 ICommandResult 再审计
            ICommandResult errorResult = ex != null
                    ? org.flowengine.domain.cqrs.command.CommandResult.fail(
                            "CMD_SYSTEM_ERROR", "命令执行异常: " + ex.getMessage())
                    : org.flowengine.domain.cqrs.command.CommandResult.fail(
                            "CMD_NULL_RESULT", "命令返回空结果");
            auditLogger.record(ctx, command, errorResult);
        } catch (Exception e) {
            log.warn("审计记录失败（异常路径），不影响主流程", e);
        } finally {
            ctx.removeAttribute(AUDITED_KEY);
        }
    }
}
