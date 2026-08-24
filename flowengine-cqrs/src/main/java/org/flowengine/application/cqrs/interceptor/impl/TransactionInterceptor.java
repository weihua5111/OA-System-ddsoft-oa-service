package org.flowengine.application.cqrs.interceptor.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.application.cqrs.interceptor.CqrsInterceptor;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 事务拦截器（说明）
 * <p>
 * 当前实现：<b>仅占位 / 标记</b>。事务的实际包裹由业务 Handler 上的
 * {@code @Transactional} 注解通过 Spring AOP 完成（参见
 * {@link org.flowengine.application.cqrs.command.UserCommandHandler} 等）。
 * <p>
 * <b>为什么不在本拦截器中包裹事务</b>
 * <ul>
 *   <li>Spring 的 {@code @Transactional} 已经基于 AOP 实现，功能完善</li>
 *   <li>拦截器再次包裹会导致事务嵌套与传播行为不一致</li>
 *   <li>业务 Handler 一般需要直接控制事务边界（{@code REQUIRED}、{@code REQUIRES_NEW} 等）</li>
 * </ul>
 * <p>
 * <b>如何使用</b>
 * <ul>
 *   <li>默认行为：在 CommandHandler 方法上添加 {@code @Transactional(rollbackFor = Exception.class)}</li>
 *   <li>高级用法：通过 {@link #wrapWithTransaction(Supplier)} 显式包裹事务（一般不推荐）</li>
 * </ul>
 *
 * @author 陈伟华
 * @since 2026-07-25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TransactionInterceptor implements CqrsInterceptor {

    /** 标记事务已开启（避免重复开启） */
    public static final String TX_INVOKER_KEY = "cqrs.tx.invoker";

    private final PlatformTransactionManager transactionManager;
    private final CqrsProperties properties;

    @Override
    public int getOrder() {
        return 50;
    }

    @Override
    public String getName() {
        return "TransactionInterceptor";
    }

    @Override
    public String getDescription() {
        return "事务拦截器（标记）：事务由 CommandHandler 上的 @Transactional 提供";
    }

    @Override
    public boolean applyToQuery() {
        return false;
    }

    /**
     * 显式事务包裹工具方法。
     * <p>
     * <b>仅供特殊场景使用</b>（如：业务 Handler 不便添加 {@code @Transactional} 时）。
     * 默认情况下请使用 {@code @Transactional} 注解。
     *
     * @param handlerCall 业务调用 Supplier
     * @return 包装后的事务执行器
     */
    public java.util.function.Function<java.util.function.Supplier<ICommandResult>, ICommandResult> wrapWithTransaction(
            java.util.function.Supplier<ICommandResult> handlerCall) {

        if (!properties.isTransactionEnabled() || transactionManager == null) {
            return supplier -> supplier.get();
        }

        DefaultTransactionDefinition def = new DefaultTransactionDefinition();
        def.setName("CQRS-Command-TX");
        def.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
        def.setIsolationLevel(TransactionDefinition.ISOLATION_DEFAULT);
        def.setTimeout(60);

        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager, def);

        return supplier -> {
            try {
                return txTemplate.execute(status -> supplier.get());
            } catch (Exception e) {
                log.error("事务执行异常", e);
                throw e;
            }
        };
    }

    @Override
    public <R extends ICommandResult> void preHandle(DispatchContext ctx, ICommand command) {
        if (!properties.isTransactionEnabled()) {
            return;
        }
        // 仅记录日志，实际事务由 @Transactional 提供
        log.trace("事务拦截器（标记）: commandType={}, commandId={}",
                ctx.getCommandType(), ctx.getCommandId());
    }

    @Override
    public void afterCompletion(DispatchContext ctx, ICommand command, Throwable ex) {
        // 事务回滚由 Spring AOP 在 @Transactional 抛出异常时自动处理
    }
}
