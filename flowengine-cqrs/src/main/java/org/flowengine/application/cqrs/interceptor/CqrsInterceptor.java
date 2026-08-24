package org.flowengine.application.cqrs.interceptor;

import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.flowengine.domain.cqrs.query.IQuery;

import java.util.function.Supplier;

/**
 * CQRS 拦截器接口
 * <p>
 * 采用 AOP 责任链模式，拦截器按 {@link #getOrder()} 升序执行：
 * <ol>
 *   <li>preHandle：进入方法前（如：MDC 注入、参数校验）</li>
 *   <li>实际 Handler 调用</li>
 *   <li>postHandle：业务执行后，结果返回前（如：审计日志、指标收集）</li>
 *   <li>afterCompletion：无论成功失败都会执行（如：MDC 清理）</li>
 * </ol>
 *
 * <h3>实现示例</h3>
 * <pre>{@code
 * @Component
 * public class LoggingInterceptor implements CqrsInterceptor {
 *     @Override
 *     public int getOrder() { return 10; }
 *
 *     @Override
 *     public <R extends ICommandResult> void preHandle(DispatchContext ctx, ICommand command) {
 *         log.info("command received: {}", command.getClass().getSimpleName());
 *     }
 *
 *     @Override
 *     public <R extends ICommandResult> void postHandle(DispatchContext ctx, ICommand command, R result) {
 *         log.info("command completed: success={}", result.isSuccess());
 *     }
 *
 *     @Override
 *     public void afterCompletion(DispatchContext ctx, ICommand command, Throwable ex) {
 *         MDC.clear();
 *     }
 * }
 * }</pre>
 *
 * @author 陈伟华 
 * @since 2026-07-25
 */
public interface CqrsInterceptor {

    // ==================== 命令拦截器 ====================

    /**
     * 命令执行前的预处理
     * <p>
     * 可执行：MDC 注入、参数校验、上下文初始化、指标埋点开始
     * <p>
     * 如果抛出异常，命令不会被执行，直接进入 {@link #afterCompletion}
     *
     * @param ctx     分发上下文
     * @param command 命令对象
     */
    default <R extends ICommandResult> void preHandle(DispatchContext ctx, ICommand command) {
    }

    /**
     * 命令执行成功后的后处理
     * <p>
     * 可执行：审计日志、指标埋点完成、缓存更新、领域事件发布
     *
     * @param ctx     分发上下文
     * @param command 命令对象
     * @param result  执行结果（业务成功/失败都进入此方法）
     */
    default <R extends ICommandResult> void postHandle(DispatchContext ctx, ICommand command, R result) {
    }

    /**
     * 命令执行完成后的最终清理（无论成功失败）
     * <p>
     * 可执行：MDC 清理、锁释放、资源关闭
     * <p>
     * 注意：此方法不应抛出异常
     *
     * @param ctx     分发上下文
     * @param command 命令对象
     * @param ex      异常（成功时为 null）
     */
    default void afterCompletion(DispatchContext ctx, ICommand command, Throwable ex) {
    }

    // ==================== 查询拦截器 ====================

    /**
     * 查询执行前的预处理
     */
    default void preQueryHandle(DispatchContext ctx, IQuery query) {
    }

    /**
     * 查询执行后的后处理
     */
    default <R> void postQueryHandle(DispatchContext ctx, IQuery query, R result) {
    }

    /**
     * 查询执行完成后的最终清理
     */
    default void afterQueryCompletion(DispatchContext ctx, IQuery query, Throwable ex) {
    }

    // ==================== 拦截器链短路（高级）====================

    /**
     * 拦截器链包装器（用于穿透调用）
     * <p>
     * 子类实现：
     * <pre>{@code
     * public <R> R proceed(ICommand command) {
     *     // 调用下一个拦截器
     *     return chain.proceed(command);
     * }
     * }</pre>
     * <p>
     * 注：本接口有两个方法，因此不是 {@code @FunctionalInterface}。
     * 如需 lambda 化，使用 {@link CommandProceed} 或 {@link QueryProceed}。
     */
    interface InterceptorChain {
        /**
         * 命令穿透
         */
        <R extends ICommandResult> R proceedCommand(ICommand command);

        /**
         * 查询穿透
         */
        <R> R proceedQuery(IQuery query);
    }

    /**
     * 单方法函数式接口：命令穿透（用于 lambda）
     */
    @FunctionalInterface
    interface CommandProceed {
        <R extends ICommandResult> R proceed(ICommand command);
    }

    /**
     * 单方法函数式接口：查询穿透（用于 lambda）
     */
    @FunctionalInterface
    interface QueryProceed {
        <R> R proceed(IQuery query);
    }

    /**
     * 拦截器优先级（升序执行）
     * <p>
     * 常用值：
     * <ul>
     *   <li>Integer.MIN_VALUE ~ 0：框架级拦截器（MDC、监控、审计）</li>
     *   <li>0 ~ 100：业务级拦截器（幂等、事务、限流）</li>
     *   <li>100 ~ Integer.MAX_VALUE：业务后置拦截器（通知、回调）</li>
     * </ul>
     */
    default int getOrder() {
        return 50;
    }

    /**
     * 是否应用于查询（默认 true）
     */
    default boolean applyToQuery() {
        return true;
    }

    /**
     * 是否应用于命令（默认 true）
     */
    default boolean applyToCommand() {
        return true;
    }

    /**
     * 拦截器名称（用于日志和监控）
     */
    default String getName() {
        return this.getClass().getSimpleName();
    }

    /**
     * 拦截器功能描述
     */
    default String getDescription() {
        return "";
    }

    /**
     * 是否在初始化时启动（用于拦截器自检）
     */
    default void init() {
    }

    /**
     * 是否在销毁时清理（用于资源释放）
     */
    default void destroy() {
    }
}
