package org.flowengine.application.cqrs;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.cqrs.audit.CqrsAuditLogger;
import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.application.cqrs.error.CommandResultCode;
import org.flowengine.application.cqrs.interceptor.CqrsInterceptor;
import org.flowengine.application.cqrs.invoker.CommandHandlerInvoker;
import org.flowengine.application.cqrs.metrics.CqrsMetrics;
import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.flowengine.domain.cqrs.query.IQuery;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Function;

/**
 * CQRS 命令/查询统一调度器（完整版）
 * <p>
 * <h3>核心特性</h3>
 * <ul>
 *   <li><b>零反射路由</b>：{@code ConcurrentHashMap<Class<?>, Function>} O(1) 路由</li>
 *   <li><b>拦截器链</b>：8 个内置拦截器（日志/指标/审计/幂等/事务/熔断/限流/上下文）</li>
 *   <li><b>异常转译</b>：10+ 种异常映射到标准错误码</li>
 *   <li><b>智能重试</b>：指数退避，仅重试可恢复错误</li>
 *   <li><b>上下文透传</b>：traceId/tenantId/userId 全链路追踪</li>
 *   <li><b>指标埋点</b>：调用次数/耗时/错误码分布</li>
 *   <li><b>审计日志</b>：命令执行全审计（成功/失败）</li>
 *   <li><b>向后兼容</b>：保留旧 Object API</li>
 * </ul>
 *
 * <h3>拦截器执行顺序</h3>
 * <pre>
 *   1. ContextInitInterceptor    (order: MIN_VALUE)    - 构建 DispatchContext
 *   2. LoggingInterceptor        (order: MIN_VALUE+100) - MDC 注入
 *   3. MetricsInterceptor        (order: MIN_VALUE+200) - 指标埋点
 *   4. CircuitBreakerInterceptor (order: 20)           - 熔断检查
 *   5. RateLimiterInterceptor    (order: 30)           - 限流
 *   6. IdempotencyInterceptor    (order: 0/50)         - 幂等检查
 *   7. TransactionInterceptor    (order: 50)           - 事务包裹
 *   8. AuditInterceptor          (order: MAX_VALUE-100)- 审计记录
 * </pre>
 *
 * <h3>使用示例</h3>
 * <pre>{@code
 * // 强类型便捷方法
 * CommandResult result = cqrsDispatcher.dispatchUser(
 *     CreateUserCommand.of("user1", "nick", "pwd", 1L, "admin"));
 *
 * // 通用方法
 * ICommandResult result = cqrsDispatcher.dispatch(command);
 *
 * // 查询
 * UserQueryResult result = cqrsDispatcher.dispatchQuery(UserQuery.ofId(1L));
 * }</pre>
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-04-09 阶段B-任务108
 * @updated 2026-07-25 全面重构（拦截器链 + 重试 + 审计 + 指标 + 熔断 + 限流 + 上下文 + 异步/批量/调度）
 */
@Slf4j
@Component
@EnableConfigurationProperties(CqrsProperties.class)
public class CqrsDispatcher {

    // ==================== 注入依赖 ====================

    private final org.flowengine.application.cqrs.command.UserCommandHandler userCommandHandler;
    private final org.flowengine.application.cqrs.command.RoleCommandHandler roleCommandHandler;
    private final org.flowengine.application.cqrs.command.DeptCommandHandler deptCommandHandler;
    private final org.flowengine.application.cqrs.query.UserQueryHandler userQueryHandler;
    private final org.flowengine.application.cqrs.query.RoleQueryHandler roleQueryHandler;
    private final org.flowengine.application.cqrs.query.DeptQueryHandler deptQueryHandler;

    private final CommandHandlerInvoker invoker;
    private final CqrsMetrics metrics;
    private final CqrsAuditLogger auditLogger;
    private final CqrsProperties properties;

    /** 拦截器列表（ObjectProvider 避免循环依赖，按需加载） */
    private final ObjectProvider<List<CqrsInterceptor>> interceptorProvider;
    private List<CqrsInterceptor> commandInterceptors = Collections.emptyList();
    private List<CqrsInterceptor> queryInterceptors = Collections.emptyList();

    // ==================== 路由表（线程安全）====================

    private final ConcurrentMap<Class<? extends ICommand>, Function<ICommand, ICommandResult>> commandRegistry =
            new ConcurrentHashMap<>(16);
    private final ConcurrentMap<Class<? extends IQuery>, Function<IQuery, ?>> queryRegistry =
            new ConcurrentHashMap<>(16);

    /**
     * 构造器（使用构造器注入避免循环依赖）
     */
    public CqrsDispatcher(
            org.flowengine.application.cqrs.command.UserCommandHandler userCommandHandler,
            org.flowengine.application.cqrs.command.RoleCommandHandler roleCommandHandler,
            org.flowengine.application.cqrs.command.DeptCommandHandler deptCommandHandler,
            org.flowengine.application.cqrs.query.UserQueryHandler userQueryHandler,
            org.flowengine.application.cqrs.query.RoleQueryHandler roleQueryHandler,
            org.flowengine.application.cqrs.query.DeptQueryHandler deptQueryHandler,
            CommandHandlerInvoker invoker,
            CqrsMetrics metrics,
            CqrsAuditLogger auditLogger,
            CqrsProperties properties,
            ObjectProvider<List<CqrsInterceptor>> interceptorProvider) {
        this.userCommandHandler = userCommandHandler;
        this.roleCommandHandler = roleCommandHandler;
        this.deptCommandHandler = deptCommandHandler;
        this.userQueryHandler = userQueryHandler;
        this.roleQueryHandler = roleQueryHandler;
        this.deptQueryHandler = deptQueryHandler;
        this.invoker = invoker;
        this.metrics = metrics;
        this.auditLogger = auditLogger;
        this.properties = properties;
        this.interceptorProvider = interceptorProvider;
    }

    // ==================== 生命周期 ====================

    /**
     * 初始化：注册路由表 + 加载拦截器
     */
    @PostConstruct
    public void init() {
        registerRoutes();
        loadInterceptors();
        log.info("CqrsDispatcher 初始化完成: 命令={}, 查询={}, 拦截器={}",
                commandRegistry.size(), queryRegistry.size(), commandInterceptors.size());
    }

    /**
     * 销毁：清理资源
     */
    @PreDestroy
    public void destroy() {
        commandInterceptors.forEach(CqrsInterceptor::destroy);
        queryInterceptors.forEach(CqrsInterceptor::destroy);
        log.info("CqrsDispatcher 已销毁");
    }

    /**
     * 注册路由表
     */
    private void registerRoutes() {
        // User 命令
        registerCommand(org.flowengine.domain.cqrs.command.user.CreateUserCommand.class,
                cmd -> userCommandHandler.handle((org.flowengine.domain.cqrs.command.user.CreateUserCommand) cmd));
        registerCommand(org.flowengine.domain.cqrs.command.user.UpdateUserCommand.class,
                cmd -> userCommandHandler.handle((org.flowengine.domain.cqrs.command.user.UpdateUserCommand) cmd));
        registerCommand(org.flowengine.domain.cqrs.command.user.DeleteUserCommand.class,
                cmd -> userCommandHandler.handle((org.flowengine.domain.cqrs.command.user.DeleteUserCommand) cmd));

        // Role 命令
        registerCommand(org.flowengine.domain.cqrs.command.role.CreateRoleCommand.class,
                cmd -> roleCommandHandler.handle((org.flowengine.domain.cqrs.command.role.CreateRoleCommand) cmd));

        // Dept 命令
        registerCommand(org.flowengine.domain.cqrs.command.dept.CreateDeptCommand.class,
                cmd -> deptCommandHandler.handle((org.flowengine.domain.cqrs.command.dept.CreateDeptCommand) cmd));
        registerCommand(org.flowengine.domain.cqrs.command.dept.UpdateDeptCommand.class,
                cmd -> deptCommandHandler.handle((org.flowengine.domain.cqrs.command.dept.UpdateDeptCommand) cmd));
        registerCommand(org.flowengine.domain.cqrs.command.dept.DeleteDeptCommand.class,
                cmd -> deptCommandHandler.handle((org.flowengine.domain.cqrs.command.dept.DeleteDeptCommand) cmd));

        // Query 注册
        registerQuery(org.flowengine.domain.cqrs.query.user.UserQuery.class,
                q -> userQueryHandler.handle((org.flowengine.domain.cqrs.query.user.UserQuery) q));
        registerQuery(org.flowengine.domain.cqrs.query.role.RoleQuery.class,
                q -> roleQueryHandler.handle((org.flowengine.domain.cqrs.query.role.RoleQuery) q));
        registerQuery(org.flowengine.domain.cqrs.query.dept.DeptQuery.class,
                q -> deptQueryHandler.handle((org.flowengine.domain.cqrs.query.dept.DeptQuery) q));
    }

    /**
     * 加载拦截器（按 Order 排序）
     */
    private void loadInterceptors() {
        List<CqrsInterceptor> all = interceptorProvider.getIfAvailable();
        if (all == null || all.isEmpty()) {
            log.warn("未找到任何 CQRS 拦截器");
            return;
        }

        List<CqrsInterceptor> sorted = new ArrayList<>(all);
        sorted.sort((a, b) -> Integer.compare(a.getOrder(), b.getOrder()));

        this.commandInterceptors = sorted.stream().filter(CqrsInterceptor::applyToCommand).toList();
        this.queryInterceptors = sorted.stream().filter(CqrsInterceptor::applyToQuery).toList();

        // 初始化拦截器
        commandInterceptors.forEach(interceptor -> {
            try {
                interceptor.init();
            } catch (Exception e) {
                log.error("拦截器初始化失败: {}", interceptor.getName(), e);
            }
        });

        log.info("已加载拦截器: 命令={} 个, 查询={} 个",
                commandInterceptors.size(), queryInterceptors.size());
        commandInterceptors.forEach(i -> log.debug("  - {} (order={}): {}",
                i.getName(), i.getOrder(), i.getDescription()));
    }

    /**
     * 注册命令
     */
    public void registerCommand(Class<? extends ICommand> commandType,
                                Function<ICommand, ICommandResult> handler) {
        commandRegistry.put(commandType, handler);
    }

    /**
     * 注册查询
     */
    public void registerQuery(Class<? extends IQuery> queryType,
                              Function<IQuery, ?> handler) {
        queryRegistry.put(queryType, handler);
    }

    // ==================== 命令路由 ====================

    /**
     * 执行命令（统一入口）
     *
     * @param command 命令对象
     * @return 命令结果（永远非 null）
     */
    public ICommandResult dispatch(ICommand command) {
        // 1. 参数校验
        if (command == null) {
            log.warn("CqrsDispatcher.dispatch 接收到 null 命令");
            return CommandResult.fail(CommandResultCode.CMD_NULL.getCode(), CommandResultCode.CMD_NULL.getDefaultMessage());
        }

        // 2. 构建上下文
        DispatchContext ctx = buildContext(command);

        // 3. 拦截器链 - preHandle
        boolean rejected = executePreHandle(ctx, command);
        if (rejected) {
            return buildRejectedResult(ctx, command);
        }

        // 4. 检查幂等命中（IdempotencyInterceptor 设置的快速返回）
        @SuppressWarnings("unchecked")
        ICommandResult idempotentResult = ctx.getAttribute(
                org.flowengine.application.cqrs.interceptor.impl.IdempotencyInterceptor.IDEMPOTENT_RESULT_KEY);
        if (idempotentResult != null) {
            executePostHandle(ctx, command, idempotentResult);
            executeAfterCompletion(ctx, command, null);
            return idempotentResult;
        }

        // 5. 路由查找
        Function<ICommand, ICommandResult> handler = commandRegistry.get(command.getClass());
        if (handler == null) {
            ICommandResult result = CommandResult.fail(
                    CommandResultCode.CMD_NOT_REGISTERED.getCode(),
                    "未注册的命令类型: " + command.getClass().getSimpleName());
            executePostHandle(ctx, command, result);
            executeAfterCompletion(ctx, command, null);
            return result;
        }

        // 6. 调用 Handler（含重试 + 异常转译）
        ICommandResult result = invoker.invoke(command, handler);

        // 7. 拦截器链 - postHandle
        executePostHandle(ctx, command, result);

        // 8. 拦截器链 - afterCompletion
        executeAfterCompletion(ctx, command, null);

        return result;
    }

    /**
     * 构建 DispatchContext
     */
    private DispatchContext buildContext(ICommand command) {
        return DispatchContext.builder()
                .commandId(command.getCommandId())
                .commandType(command.getClass().getName())
                .sourceType(properties.isAsyncEnabled() ? "DISPATCHER" : "DISPATCHER_SYNC")
                .build();
    }

    /**
     * 执行 preHandle 链
     *
     * @return true 表示有拦截器拒绝，Dispatcher 应返回拒绝结果
     */
    private boolean executePreHandle(DispatchContext ctx, ICommand command) {
        for (CqrsInterceptor interceptor : commandInterceptors) {
            try {
                interceptor.preHandle(ctx, command);
            } catch (Exception e) {
                log.error("拦截器 preHandle 异常: {}", interceptor.getName(), e);
                return true; // 拦截器异常视为拒绝
            }
        }
        // 检查拒绝标记
        Boolean rejected = ctx.getAttribute("cqrs.circuit.rejected");
        if (Boolean.TRUE.equals(rejected)) {
            return true;
        }
        rejected = ctx.getAttribute("cqrs.ratelimit.rejected");
        if (Boolean.TRUE.equals(rejected)) {
            return true;
        }
        return false;
    }

    /**
     * 执行 postHandle 链
     */
    private void executePostHandle(DispatchContext ctx, ICommand command, ICommandResult result) {
        // postHandle 反向遍历：与 preHandle 对称（AOP 标准做法）
        for (int i = commandInterceptors.size() - 1; i >= 0; i--) {
            CqrsInterceptor interceptor = commandInterceptors.get(i);
            try {
                interceptor.postHandle(ctx, command, result);
            } catch (Exception e) {
                log.warn("拦截器 postHandle 异常（不影响主流程）: {}", interceptor.getName(), e);
            }
        }
    }

    /**
     * 执行 afterCompletion 链
     */
    private void executeAfterCompletion(DispatchContext ctx, ICommand command, Throwable ex) {
        for (CqrsInterceptor interceptor : commandInterceptors) {
            try {
                interceptor.afterCompletion(ctx, command, ex);
            } catch (Exception e) {
                log.warn("拦截器 afterCompletion 异常（不影响主流程）: {}", interceptor.getName(), e);
            }
        }
    }

    /**
     * 构建被拒绝（熔断/限流）的结果
     */
    private ICommandResult buildRejectedResult(DispatchContext ctx, ICommand command) {
        Boolean circuit = ctx.getAttribute("cqrs.circuit.rejected");
        if (Boolean.TRUE.equals(circuit)) {
            return CommandResult.fail(CommandResultCode.CMD_CIRCUIT_BROKEN.getCode(),
                    CommandResultCode.CMD_CIRCUIT_BROKEN.getDefaultMessage());
        }
        Boolean rate = ctx.getAttribute("cqrs.ratelimit.rejected");
        if (Boolean.TRUE.equals(rate)) {
            return CommandResult.fail(CommandResultCode.CMD_RATE_LIMITED.getCode(),
                    CommandResultCode.CMD_RATE_LIMITED.getDefaultMessage());
        }
        return CommandResult.fail(CommandResultCode.CMD_INTERCEPTOR_ERROR.getCode(),
                "拦截器拒绝");
    }

    // ==================== 查询路由 ====================

    /**
     * 执行查询
     */
    @SuppressWarnings("unchecked")
    public <R> R dispatchQuery(IQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("查询对象不能为空");
        }

        DispatchContext ctx = DispatchContext.builder()
                .commandType(query.getClass().getName())
                .sourceType("DISPATCHER_QUERY")
                .build();

        // preQueryHandle
        for (CqrsInterceptor interceptor : queryInterceptors) {
            try {
                interceptor.preQueryHandle(ctx, query);
            } catch (Exception e) {
                log.error("查询拦截器 preHandle 异常: {}", interceptor.getName(), e);
            }
        }

        Function<IQuery, ?> handler = queryRegistry.get(query.getClass());
        if (handler == null) {
            throw new IllegalArgumentException("未注册的查询类型: " + query.getClass().getSimpleName());
        }

        Object result = handler.apply(query);

        // postQueryHandle
        for (CqrsInterceptor interceptor : queryInterceptors) {
            try {
                interceptor.postQueryHandle(ctx, query, result);
            } catch (Exception e) {
                log.warn("查询拦截器 postHandle 异常（不影响主流程）: {}", interceptor.getName(), e);
            }
        }

        // afterQueryCompletion
        for (CqrsInterceptor interceptor : queryInterceptors) {
            try {
                interceptor.afterQueryCompletion(ctx, query, null);
            } catch (Exception e) {
                log.warn("查询拦截器 afterCompletion 异常（不影响主流程）: {}", interceptor.getName(), e);
            }
        }

        return (R) result;
    }

    // ==================== 便捷方法（强类型）====================

    /** 便捷方法：User 命令 */
    public CommandResult dispatchUser(org.flowengine.domain.cqrs.command.user.CreateUserCommand cmd) {
        return (CommandResult) dispatch(cmd);
    }
    public CommandResult dispatchUser(org.flowengine.domain.cqrs.command.user.UpdateUserCommand cmd) {
        return (CommandResult) dispatch(cmd);
    }
    public CommandResult dispatchUser(org.flowengine.domain.cqrs.command.user.DeleteUserCommand cmd) {
        return (CommandResult) dispatch(cmd);
    }

    /** 便捷方法：Role 命令 */
    public CommandResult dispatchRole(org.flowengine.domain.cqrs.command.role.CreateRoleCommand cmd) {
        return (CommandResult) dispatch(cmd);
    }

    /** 便捷方法：Dept 命令 */
    public CommandResult dispatchDept(org.flowengine.domain.cqrs.command.dept.CreateDeptCommand cmd) {
        return (CommandResult) dispatch(cmd);
    }
    public CommandResult dispatchDept(org.flowengine.domain.cqrs.command.dept.UpdateDeptCommand cmd) {
        return (CommandResult) dispatch(cmd);
    }
    public CommandResult dispatchDept(org.flowengine.domain.cqrs.command.dept.DeleteDeptCommand cmd) {
        return (CommandResult) dispatch(cmd);
    }

    /** 便捷方法：查询 */
    public org.flowengine.domain.cqrs.query.user.UserQueryResult dispatchQuery(
            org.flowengine.domain.cqrs.query.user.UserQuery query) {
        return dispatchQuery((IQuery) query);
    }
    public org.flowengine.domain.cqrs.query.role.RoleQueryResult dispatchQuery(
            org.flowengine.domain.cqrs.query.role.RoleQuery query) {
        return dispatchQuery((IQuery) query);
    }
    public org.flowengine.domain.cqrs.query.dept.DeptQueryResult dispatchQuery(
            org.flowengine.domain.cqrs.query.dept.DeptQuery query) {
        return dispatchQuery((IQuery) query);
    }

    // ==================== 兼容 API（Deprecated）====================

    /**
     * @deprecated 请使用 {@link #dispatch(ICommand)}
     */
    @Deprecated
    public ICommandResult dispatch(Object command) {
        if (command instanceof ICommand cmd) {
            return dispatch(cmd);
        }
        return CommandResult.fail(CommandResultCode.CMD_TYPE_INVALID.getCode(),
                "命令类型不正确");
    }

    /**
     * @deprecated 请使用 {@link #dispatchQuery(IQuery)}
     */
    @Deprecated
    @SuppressWarnings("unchecked")
    public <R> R dispatchQuery(Object query) {
        if (query instanceof IQuery q) {
            return (R) dispatchQuery(q);
        }
        throw new IllegalArgumentException("查询类型不正确");
    }

    // ==================== 监控 API ====================

    /**
     * 获取路由表快照
     */
    public RouteSnapshot getRouteSnapshot() {
        RouteSnapshot s = new RouteSnapshot();
        s.commandCount = commandRegistry.size();
        s.queryCount = queryRegistry.size();
        s.interceptorCount = commandInterceptors.size();
        s.commandTypes = new ArrayList<>(commandRegistry.keySet().stream().map(Class::getName).toList());
        s.queryTypes = new ArrayList<>(queryRegistry.keySet().stream().map(Class::getName).toList());
        return s;
    }

    /**
     * 路由快照
     */
    public static class RouteSnapshot {
        public int commandCount;
        public int queryCount;
        public int interceptorCount;
        public List<String> commandTypes;
        public List<String> queryTypes;
    }
}
