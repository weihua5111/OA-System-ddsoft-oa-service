package org.flowengine.application.cqrs.interceptor.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.application.cqrs.interceptor.CqrsInterceptor;
import org.flowengine.application.cqrs.metrics.CqrsMetrics;
import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 幂等拦截器
 * <p>
 * 职责：
 * <ol>
 *   <li>在 preHandle 阶段检查 commandId 是否已处理（命中则直接返回幂等结果，不再执行业务）</li>
 *   <li>利用 Spring 上下文获取 IdempotentService（避免硬依赖）</li>
 * </ol>
 * <p>
 * 注意事项：
 * <ul>
 *   <li>本拦截器是"前置幂等"，业务 Handler 仍可能再次执行幂等检查（双重保险）</li>
 *   <li>IdempotentService 是可选依赖：通过 ApplicationContext 获取，找不到则跳过</li>
 * </ul>
 *
 * @author 陈伟华
 * @since 2026-07-25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotencyInterceptor implements CqrsInterceptor {

    /** 标记幂等结果（业务 Handler 不再执行） */
    public static final String IDEMPOTENT_RESULT_KEY = "cqrs.idempotent.result";

    /** 幂等服务 Bean 名（在 flowengine-domain 中定义） */
    private static final String IDEMPOTENT_SERVICE_BEAN = "idempotentService";

    private final ApplicationContext applicationContext;
    private final CqrsProperties properties;
    private final CqrsMetrics metrics;

    @Override
    public int getOrder() {
        return 0; // 早期拦截
    }

    @Override
    public String getName() {
        return "IdempotencyInterceptor";
    }

    @Override
    public String getDescription() {
        return "基于 commandId 的前置幂等检查";
    }

    @Override
    public <R extends ICommandResult> void preHandle(DispatchContext ctx, ICommand command) {
        String commandId = command.getCommandId();
        if (commandId == null || commandId.isEmpty()) {
            log.warn("命令缺少 commandId，跳过幂等检查: commandType={}",
                    command.getClass().getSimpleName());
            return;
        }

        Object idempotentService = getIdempotentService();
        if (idempotentService == null) {
            log.debug("未找到 IdempotentService Bean，跳过幂等检查");
            return;
        }

        try {
            // 反射调用 tryLock 和 isProcessed（避免硬依赖领域层接口）
            long ttlMs = properties.getTimeout().getCommandTimeoutMs() * 2; // 简化策略
            Boolean locked = invoke(idempotentService, "tryLock", commandId, ttlMs);
            if (locked == null || !locked) {
                Boolean processed = invoke(idempotentService, "isProcessed", commandId);
                if (Boolean.TRUE.equals(processed)) {
                    log.info("命令幂等命中，跳过执行: commandId={}, commandType={}",
                            commandId, ctx.getCommandType());
                    metrics.recordIdempotentHit(ctx.getCommandType());

                    // 设置幂等结果（Dispatcher 会优先使用）
                    ICommandResult idempotentResult = CommandResult.ok(
                            "操作已完成（幂等）",
                            Map.of("idempotent", true));
                    ctx.setAttribute(IDEMPOTENT_RESULT_KEY, idempotentResult);
                }
            }
        } catch (Exception e) {
            log.warn("幂等检查失败，继续执行业务: commandId={}", commandId, e);
        }
    }

    @Override
    public void afterCompletion(DispatchContext ctx, ICommand command, Throwable ex) {
        // 异常时也要释放锁（tryLock 获取的锁）
        if (ex != null) {
            String commandId = command.getCommandId();
            Object idempotentService = getIdempotentService();
            if (commandId != null && idempotentService != null) {
                try {
                    invoke(idempotentService, "releaseLock", commandId);
                } catch (Exception ignored) {
                    // ignore
                }
            }
        }
    }

    private Object getIdempotentService() {
        try {
            return applicationContext.getBean(IDEMPOTENT_SERVICE_BEAN);
        } catch (Exception e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private <T> T invoke(Object target, String method, Object... args) {
        if (target == null) return null;
        try {
            // 简化：使用 tryLock(String, long) 和 isProcessed(String) 签名
            if ("tryLock".equals(method)) {
                java.lang.reflect.Method m = target.getClass()
                        .getMethod("tryLock", String.class, long.class);
                boolean locked = (boolean) m.invoke(target, args);
                return (T) Boolean.valueOf(locked);
            } else if ("isProcessed".equals(method) || "releaseLock".equals(method)) {
                java.lang.reflect.Method m = target.getClass()
                        .getMethod(method, String.class);
                return (T) m.invoke(target, args[0]);
            }
            log.warn("幂等拦截器不支持的方法: {}", method);
            return null;
        } catch (NoSuchMethodException e) {
            // 反射失败说明 IdempotentService 接口变更，记录诊断信息
            log.warn("IdempotentService.{} 方法签名不匹配: {}", method, e.getMessage());
            return null;
        } catch (Exception e) {
            log.warn("幂等反射调用异常: method={}, error={}", method, e.getMessage());
            return null;
        }
    }
}
