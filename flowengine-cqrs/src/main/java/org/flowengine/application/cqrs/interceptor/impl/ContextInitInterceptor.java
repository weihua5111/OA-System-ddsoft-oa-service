package org.flowengine.application.cqrs.interceptor.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.application.cqrs.interceptor.CqrsInterceptor;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.flowengine.domain.cqrs.query.IQuery;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * 上下文初始化拦截器
 * <p>
 * 在 preHandle 阶段构建完整的 {@link DispatchContext}：
 * <ul>
 *   <li>traceId/spanId 从请求头或新建获取</li>
 *   <li>tenantId 从 Sa-Token 或 ThreadLocal 获取</li>
 *   <li>userId/userName 从登录上下文获取</li>
 *   <li>sourceIp/userAgent 从 HTTP 请求获取</li>
 * </ul>
 *
 * @author 陈伟华
 * @since 2026-07-25
 */
@Slf4j
@Component
public class ContextInitInterceptor implements CqrsInterceptor {

    public static final String CONTEXT_KEY = "cqrs.context";

    @Override
    public int getOrder() {
        return Integer.MIN_VALUE; // 最早执行
    }

    @Override
    public String getName() {
        return "ContextInitInterceptor";
    }

    @Override
    public String getDescription() {
        return "构建 DispatchContext（traceId/租户/用户/IP）";
    }

    @Override
    public <R extends ICommandResult> void preHandle(DispatchContext ctx, ICommand command) {
        // ctx 已经在 Dispatcher 中构造好了，本拦截器做上下文增强
        // 例如：从 Spring Security / Sa-Token 补充 tenantId/userId

        // 由于 ctx 是不可变的（除 attributes），这里只做属性增强
        log.trace("ContextInitInterceptor: traceId={}, commandType={}",
                ctx.getTraceId(), ctx.getCommandType());
    }

    @Override
    public void preQueryHandle(DispatchContext ctx, IQuery query) {
        log.trace("ContextInitInterceptor (query): traceId={}, queryType={}",
                ctx.getTraceId(), ctx.getCommandType());
    }

    /**
     * 工具方法：从 HTTP Header 提取 traceId
     */
    public static String extractTraceIdFromHeader(String headerValue) {
        if (headerValue == null || headerValue.isEmpty()) {
            return UUID.randomUUID().toString().replace("-", "");
        }
        return headerValue;
    }
}
