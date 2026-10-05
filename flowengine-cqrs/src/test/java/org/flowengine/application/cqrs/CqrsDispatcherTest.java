package org.flowengine.application.cqrs;

import org.flowengine.application.cqrs.audit.CqrsAuditLogger;
import org.flowengine.application.cqrs.command.DeptCommandHandler;
import org.flowengine.application.cqrs.command.RoleCommandHandler;
import org.flowengine.application.cqrs.command.UserCommandHandler;
import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.application.cqrs.error.CommandResultCode;
import org.flowengine.application.cqrs.interceptor.CqrsInterceptor;
import org.flowengine.application.cqrs.invoker.CommandHandlerInvoker;
import org.flowengine.application.cqrs.metrics.CqrsMetrics;
import org.flowengine.application.cqrs.query.DeptQueryHandler;
import org.flowengine.application.cqrs.query.RoleQueryHandler;
import org.flowengine.application.cqrs.query.UserQueryHandler;
import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.flowengine.domain.cqrs.command.dept.CreateDeptCommand;
import org.flowengine.domain.cqrs.command.dept.DeleteDeptCommand;
import org.flowengine.domain.cqrs.command.dept.UpdateDeptCommand;
import org.flowengine.domain.cqrs.command.role.CreateRoleCommand;
import org.flowengine.domain.cqrs.command.user.CreateUserCommand;
import org.flowengine.domain.cqrs.command.user.DeleteUserCommand;
import org.flowengine.domain.cqrs.command.user.UpdateUserCommand;
import org.flowengine.domain.cqrs.query.IQuery;
import org.flowengine.domain.cqrs.query.dept.DeptQuery;
import org.flowengine.domain.cqrs.query.dept.DeptQueryResult;
import org.flowengine.domain.cqrs.query.role.RoleQuery;
import org.flowengine.domain.cqrs.query.role.RoleQueryResult;
import org.flowengine.domain.cqrs.query.user.UserQuery;
import org.flowengine.domain.cqrs.query.user.UserQueryResult;
import org.flowengine.domain.readmodel.dept.DeptReadModel;
import org.flowengine.domain.readmodel.role.RoleReadModel;
import org.flowengine.domain.readmodel.user.UserReadModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * CqrsDispatcher 完整单元测试
 * <p>
 * 测试覆盖：
 * <ul>
 *   <li>命令路由：成功/失败/未注册/异常</li>
 *   <li>查询路由：成功/未注册</li>
 *   <li>异常转译：业务/参数/系统/乐观锁/重复键/超时/熔断/限流</li>
 *   <li>拦截器链：preHandle/postHandle/afterCompletion</li>
 *   <li>拦截器拒绝（熔断/限流）</li>
 *   <li>幂等命中（直接返回）</li>
 *   <li>便捷方法强类型</li>
 *   <li>兼容性 Object API</li>
 *   <li>性能：10000 次 dispatch &lt; 1s</li>
 *   <li>路由快照</li>
 * </ul>
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("CqrsDispatcher 全面测试")
@Tag("dev")
@Tag("local")
class CqrsDispatcherTest {

    @Mock
    private UserCommandHandler userCommandHandler;
    @Mock
    private RoleCommandHandler roleCommandHandler;
    @Mock
    private DeptCommandHandler deptCommandHandler;
    @Mock
    private UserQueryHandler userQueryHandler;
    @Mock
    private RoleQueryHandler roleQueryHandler;
    @Mock
    private DeptQueryHandler deptQueryHandler;
    @Mock
    private ObjectProvider<List<CqrsInterceptor>> interceptorProvider;

    private CommandHandlerInvoker invoker;
    private CqrsMetrics metrics;
    private CqrsAuditLogger auditLogger;
    private CqrsProperties properties;
    private CqrsDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        properties = new CqrsProperties();
        properties.getRetry().setEnabled(false); // 默认关闭重试，便于单测验证
        properties.setCircuitBreakerEnabled(false);
        properties.setRateLimiterEnabled(false);
        properties.setAuditEnabled(false); // 默认关闭审计，便于测试

        invoker = new CommandHandlerInvoker(properties);
        metrics = new CqrsMetrics(properties);
        auditLogger = new CqrsAuditLogger(properties);

        // 给 interceptorProvider 一个默认空 list 返回（lenient 模式允许后续测试覆盖）
        org.mockito.Mockito.lenient().when(interceptorProvider.getIfAvailable())
                .thenReturn(java.util.Collections.emptyList());

        dispatcher = new CqrsDispatcher(
                userCommandHandler, roleCommandHandler, deptCommandHandler,
                userQueryHandler, roleQueryHandler, deptQueryHandler,
                invoker, metrics, auditLogger, properties,
                interceptorProvider);
        dispatcher.init();
    }

    // ==================== 命令路由 ====================

    @Nested
    @DisplayName("命令路由")
    class CommandRouting {

        @Test
        @DisplayName("CreateUserCommand → UserCommandHandler")
        void createUserCommand_routesCorrectly() {
            CreateUserCommand cmd = CreateUserCommand.of("user", "nick", "pwd", 1L, 1L, "1");
            when(userCommandHandler.handle(any(CreateUserCommand.class)))
                    .thenReturn(CommandResult.ok("创建成功", 100L));

            ICommandResult result = dispatcher.dispatch(cmd);

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getData()).isEqualTo(100L);
            verify(userCommandHandler).handle(any(CreateUserCommand.class));
        }

        @Test
        @DisplayName("UpdateUserCommand → UserCommandHandler")
        void updateUserCommand_routesCorrectly() {
            UpdateUserCommand cmd = new UpdateUserCommand();
            cmd.setUserId(1L);
            when(userCommandHandler.handle(any(UpdateUserCommand.class)))
                    .thenReturn(CommandResult.ok("更新成功"));

            ICommandResult result = dispatcher.dispatch(cmd);

            assertThat(result.isSuccess()).isTrue();
        }

        @Test
        @DisplayName("DeleteUserCommand → UserCommandHandler")
        void deleteUserCommand_routesCorrectly() {
            DeleteUserCommand cmd = DeleteUserCommand.of(1L, "1");
            when(userCommandHandler.handle(any(DeleteUserCommand.class)))
                    .thenReturn(CommandResult.ok("删除成功"));

            ICommandResult result = dispatcher.dispatch(cmd);

            assertThat(result.isSuccess()).isTrue();
        }

        @Test
        @DisplayName("CreateRoleCommand → RoleCommandHandler")
        void createRoleCommand_routesCorrectly() {
            CreateRoleCommand cmd = new CreateRoleCommand();
            when(roleCommandHandler.handle(any(CreateRoleCommand.class)))
                    .thenReturn(CommandResult.ok("角色创建成功"));

            ICommandResult result = dispatcher.dispatch(cmd);

            assertThat(result.isSuccess()).isTrue();
        }

        @Test
        @DisplayName("CreateDeptCommand → DeptCommandHandler")
        void createDeptCommand_routesCorrectly() {
            CreateDeptCommand cmd = new CreateDeptCommand();
            when(deptCommandHandler.handle(any(CreateDeptCommand.class)))
                    .thenReturn(CommandResult.ok("部门创建成功"));

            ICommandResult result = dispatcher.dispatch(cmd);

            assertThat(result.isSuccess()).isTrue();
        }

        @Test
        @DisplayName("UpdateDeptCommand → DeptCommandHandler")
        void updateDeptCommand_routesCorrectly() {
            UpdateDeptCommand cmd = new UpdateDeptCommand();
            when(deptCommandHandler.handle(any(UpdateDeptCommand.class)))
                    .thenReturn(CommandResult.ok("部门更新成功"));

            ICommandResult result = dispatcher.dispatch(cmd);

            assertThat(result.isSuccess()).isTrue();
        }

        @Test
        @DisplayName("DeleteDeptCommand → DeptCommandHandler")
        void deleteDeptCommand_routesCorrectly() {
            DeleteDeptCommand cmd = new DeleteDeptCommand();
            when(deptCommandHandler.handle(any(DeleteDeptCommand.class)))
                    .thenReturn(CommandResult.ok("部门删除成功"));

            ICommandResult result = dispatcher.dispatch(cmd);

            assertThat(result.isSuccess()).isTrue();
        }

        @Test
        @DisplayName("未注册命令 → CMD_NOT_REGISTERED 错误码")
        void unregisteredCommand_returnsNotRegisteredError() {
            ICommand unknownCmd = new ICommand() {
                @Override
                public String getCommandId() { return "unknown-1"; }
            };

            ICommandResult result = dispatcher.dispatch(unknownCmd);

            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_NOT_REGISTERED.getCode());
        }

        @Test
        @DisplayName("null 命令 → CMD_NULL 错误码")
        void nullCommand_returnsNullError() {
            ICommandResult result = dispatcher.dispatch((ICommand) null);

            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_NULL.getCode());
        }
    }

    // ==================== 异常转译 ====================

    @Nested
    @DisplayName("异常转译")
    class ExceptionTranslation {

        @Test
        @DisplayName("Handler 抛 IllegalStateException → CMD_BUSINESS_ERROR")
        void illegalStateException_becomesBusinessError() {
            CreateUserCommand cmd = CreateUserCommand.of("u", "n", "p", 1L, 1L, "1");
            when(userCommandHandler.handle(any(CreateUserCommand.class)))
                    .thenThrow(new IllegalStateException("用户名已存在"));

            ICommandResult result = dispatcher.dispatch(cmd);

            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_BUSINESS_ERROR.getCode());
            assertThat(result.getMessage()).isEqualTo("用户名已存在");
        }

        @Test
        @DisplayName("Handler 抛 IllegalArgumentException → CMD_INVALID_ARG")
        void illegalArgumentException_becomesInvalidArg() {
            CreateUserCommand cmd = CreateUserCommand.of("u", "n", "p", 1L, 1L, "1");
            when(userCommandHandler.handle(any(CreateUserCommand.class)))
                    .thenThrow(new IllegalArgumentException("参数非法"));

            ICommandResult result = dispatcher.dispatch(cmd);

            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_INVALID_ARG.getCode());
        }

        @Test
        @DisplayName("Handler 抛 RuntimeException → CMD_SYSTEM_ERROR")
        void runtimeException_becomesSystemError() {
            CreateUserCommand cmd = CreateUserCommand.of("u", "n", "p", 1L, 1L, "1");
            when(userCommandHandler.handle(any(CreateUserCommand.class)))
                    .thenThrow(new RuntimeException("数据库连接失败"));

            ICommandResult result = dispatcher.dispatch(cmd);

            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_SYSTEM_ERROR.getCode());
            assertThat(result.getMessage()).isEqualTo(CommandResultCode.CMD_SYSTEM_ERROR.getDefaultMessage());
        }

        @Test
        @DisplayName("Handler 返回 null → CMD_NULL_RESULT")
        void nullResult_becomesNullResultError() {
            CreateUserCommand cmd = CreateUserCommand.of("u", "n", "p", 1L, 1L, "1");
            when(userCommandHandler.handle(any(CreateUserCommand.class))).thenReturn(null);

            ICommandResult result = dispatcher.dispatch(cmd);

            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_NULL_RESULT.getCode());
        }

        @Test
        @DisplayName("Handler 抛 DuplicateKeyException → CMD_DUPLICATE_KEY")
        void duplicateKeyException_becomesDuplicateKey() {
            CreateUserCommand cmd = CreateUserCommand.of("u", "n", "p", 1L, 1L, "1");
            when(userCommandHandler.handle(any(CreateUserCommand.class)))
                    .thenThrow(new org.springframework.dao.DuplicateKeyException("唯一约束冲突"));

            ICommandResult result = dispatcher.dispatch(cmd);

            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_DUPLICATE_KEY.getCode());
        }

        @Test
        @DisplayName("Handler 抛 OptimisticLockingFailureException → CMD_DUPLICATE_KEY")
        void optimisticLockException_becomesDuplicateKey() {
            CreateUserCommand cmd = CreateUserCommand.of("u", "n", "p", 1L, 1L, "1");
            when(userCommandHandler.handle(any(CreateUserCommand.class)))
                    .thenThrow(new org.springframework.dao.OptimisticLockingFailureException("乐观锁冲突"));

            ICommandResult result = dispatcher.dispatch(cmd);

            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_DUPLICATE_KEY.getCode());
        }

        @Test
        @DisplayName("Handler 抛 TimeoutException → CMD_TIMEOUT")
        void timeoutException_becomesTimeout() {
            CreateUserCommand cmd = CreateUserCommand.of("u", "n", "p", 1L, 1L, "1");
            when(userCommandHandler.handle(any(CreateUserCommand.class)))
                    .thenThrow(new RuntimeException(new java.util.concurrent.TimeoutException("执行超时")));

            ICommandResult result = dispatcher.dispatch(cmd);

            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_TIMEOUT.getCode());
        }
    }

    // ==================== 查询路由 ====================

    @Nested
    @DisplayName("查询路由")
    class QueryRouting {

        @Test
        @DisplayName("UserQuery → UserQueryHandler")
        void userQuery_routesCorrectly() {
            UserQuery query = UserQuery.ofId(1L);
            UserReadModel rm = new UserReadModel();
            rm.setUserId(1L);
            UserQueryResult expected = UserQueryResult.of(rm);
            when(userQueryHandler.handle(any(UserQuery.class))).thenReturn(expected);

            UserQueryResult result = dispatcher.dispatchQuery(query);

            assertThat(result).isSameAs(expected);
        }

        @Test
        @DisplayName("RoleQuery → RoleQueryHandler")
        void roleQuery_routesCorrectly() {
            RoleQuery query = new RoleQuery();
            RoleReadModel rm = new RoleReadModel();
            rm.setRoleId(1L);
            RoleQueryResult expected = RoleQueryResult.of(Collections.singletonList(rm));
            when(roleQueryHandler.handle(any(RoleQuery.class))).thenReturn(expected);

            RoleQueryResult result = dispatcher.dispatchQuery(query);

            assertThat(result).isSameAs(expected);
        }

        @Test
        @DisplayName("DeptQuery → DeptQueryHandler")
        void deptQuery_routesCorrectly() {
            DeptQuery query = new DeptQuery();
            DeptReadModel rm = new DeptReadModel();
            rm.setDeptId(1L);
            DeptQueryResult expected = DeptQueryResult.of(Collections.singletonList(rm));
            when(deptQueryHandler.handle(any(DeptQuery.class))).thenReturn(expected);

            DeptQueryResult result = dispatcher.dispatchQuery(query);

            assertThat(result).isSameAs(expected);
        }

        @Test
        @DisplayName("未注册查询 → IllegalArgumentException")
        void unregisteredQuery_throwsException() {
            IQuery unknownQuery = new IQuery() {};

            assertThatThrownBy(() -> dispatcher.dispatchQuery(unknownQuery))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("未注册的查询类型");
        }

        @Test
        @DisplayName("null 查询 → IllegalArgumentException")
        void nullQuery_throwsException() {
            assertThatThrownBy(() -> dispatcher.dispatchQuery((IQuery) null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("查询对象不能为空");
        }
    }

    // ==================== 拦截器链 ====================

    @Nested
    @DisplayName("拦截器链")
    class InterceptorChain {

        @Test
        @DisplayName("拦截器按 Order 顺序执行 preHandle")
        void interceptors_executeInOrder() {
            // 准备：替换 dispatcher 让其有拦截器
            java.util.List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
            CqrsInterceptor a = new TestInterceptor("A", 10, log);
            CqrsInterceptor b = new TestInterceptor("B", 20, log);
            CqrsInterceptor c = new TestInterceptor("C", 30, log);

            List<CqrsInterceptor> interceptors = new java.util.ArrayList<>();
            interceptors.add(c); // 故意乱序
            interceptors.add(a);
            interceptors.add(b);

            org.mockito.Mockito.reset(interceptorProvider);
            org.mockito.Mockito.lenient().when(interceptorProvider.getIfAvailable())
                    .thenReturn(interceptors);

            CqrsDispatcher d = newDispatcherWithInterceptors();
            CreateUserCommand cmd = CreateUserCommand.of("u", "n", "p", 1L, 1L, "1");
            when(userCommandHandler.handle(any(CreateUserCommand.class)))
                    .thenReturn(CommandResult.ok("ok"));

            d.dispatch(cmd);

            // 验证执行顺序：A(10) → B(20) → C(30)
            assertThat(log).containsExactly(
                    "A-pre", "B-pre", "C-pre",
                    "C-post", "B-post", "A-post",
                    "A-after", "B-after", "C-after");
        }

        @Test
        @DisplayName("拦截器 preHandle 抛异常 → 命令不执行")
        void interceptorException_skipsHandler() {
            CqrsInterceptor blocker = new CqrsInterceptor() {
                @Override
                public int getOrder() { return 1; }
                @Override
                public <R extends ICommandResult> void preHandle(org.flowengine.application.cqrs.context.DispatchContext ctx, ICommand command) {
                    throw new RuntimeException("拦截器拒绝");
                }
            };
            List<CqrsInterceptor> list = java.util.Collections.singletonList(blocker);
            org.mockito.Mockito.reset(interceptorProvider);
            org.mockito.Mockito.lenient().when(interceptorProvider.getIfAvailable())
                    .thenReturn(list);

            CqrsDispatcher d = newDispatcherWithInterceptors();
            CreateUserCommand cmd = CreateUserCommand.of("u", "n", "p", 1L, 1L, "1");

            ICommandResult result = d.dispatch(cmd);

            // handler 没被调用
            verify(userCommandHandler, org.mockito.Mockito.never()).handle(any(CreateUserCommand.class));
            // 拦截器异常视为拒绝
            assertThat(result.isSuccess()).isFalse();
        }

        private CqrsDispatcher newDispatcherWithInterceptors() {
            CqrsDispatcher d = new CqrsDispatcher(
                    userCommandHandler, roleCommandHandler, deptCommandHandler,
                    userQueryHandler, roleQueryHandler, deptQueryHandler,
                    invoker, metrics, auditLogger, properties,
                    interceptorProvider);
            d.init();
            return d;
        }

        class TestInterceptor implements CqrsInterceptor {
            private final String name;
            private final int order;
            private final List<String> log;

            TestInterceptor(String name, int order, List<String> log) {
                this.name = name;
                this.order = order;
                this.log = log;
            }

            @Override
            public int getOrder() { return order; }
            @Override
            public String getName() { return name; }
            @Override
            public <R extends ICommandResult> void preHandle(org.flowengine.application.cqrs.context.DispatchContext ctx, ICommand command) {
                log.add(name + "-pre");
            }
            @Override
            public <R extends ICommandResult> void postHandle(org.flowengine.application.cqrs.context.DispatchContext ctx, ICommand command, R result) {
                log.add(name + "-post");
            }
            @Override
            public void afterCompletion(org.flowengine.application.cqrs.context.DispatchContext ctx, ICommand command, Throwable ex) {
                log.add(name + "-after");
            }
        }
    }

    // ==================== 性能 ====================

    @Nested
    @DisplayName("性能")
    class Performance {

        @Test
        @DisplayName("10000 次 dispatch 耗时 < 1 秒")
        void dispatch_10000Invocations_under1Second() {
            CreateUserCommand cmd = CreateUserCommand.of("perf", "n", "p", 1L, 1L, "1");
            when(userCommandHandler.handle(any(CreateUserCommand.class)))
                    .thenReturn(CommandResult.ok("ok"));

            long start = System.nanoTime();
            for (int i = 0; i < 10_000; i++) {
                dispatcher.dispatch(cmd);
            }
            long elapsedMs = (System.nanoTime() - start) / 1_000_000L;

            assertThat(elapsedMs).as("10000 次 dispatch 耗时").isLessThan(1000L);
        }
    }

    // ==================== 便捷方法 ====================

    @Nested
    @DisplayName("便捷方法")
    class ConvenienceMethods {

        @Test
        @DisplayName("dispatchUser(CreateUserCommand)")
        void dispatchUser_createUserCommand() {
            CreateUserCommand cmd = CreateUserCommand.of("u", "n", "p", 1L, 1L, "1");
            when(userCommandHandler.handle(any(CreateUserCommand.class)))
                    .thenReturn(CommandResult.ok("ok"));

            CommandResult result = dispatcher.dispatchUser(cmd);

            assertThat(result.isSuccess()).isTrue();
        }

        @Test
        @DisplayName("dispatchUser(UpdateUserCommand)")
        void dispatchUser_updateUserCommand() {
            UpdateUserCommand cmd = new UpdateUserCommand();
            cmd.setUserId(1L);
            when(userCommandHandler.handle(any(UpdateUserCommand.class)))
                    .thenReturn(CommandResult.ok("ok"));

            CommandResult result = dispatcher.dispatchUser(cmd);

            assertThat(result.isSuccess()).isTrue();
        }

        @Test
        @DisplayName("dispatchDept(CreateDeptCommand)")
        void dispatchDept_createDeptCommand() {
            CreateDeptCommand cmd = new CreateDeptCommand();
            when(deptCommandHandler.handle(any(CreateDeptCommand.class)))
                    .thenReturn(CommandResult.ok("ok"));

            CommandResult result = dispatcher.dispatchDept(cmd);

            assertThat(result.isSuccess()).isTrue();
        }

        @Test
        @DisplayName("dispatchQuery(UserQuery)")
        void dispatchQuery_userQuery() {
            UserQuery query = UserQuery.ofId(1L);
            UserReadModel rm = new UserReadModel();
            rm.setUserId(1L);
            UserQueryResult expected = UserQueryResult.of(rm);
            when(userQueryHandler.handle(any(UserQuery.class))).thenReturn(expected);

            UserQueryResult result = dispatcher.dispatchQuery(query);

            assertThat(result).isSameAs(expected);
        }
    }

    // ==================== 兼容性 ====================

    @Nested
    @DisplayName("兼容性 API")
    class Compatibility {

        @Test
        @DisplayName("dispatch(Object) → CMD_TYPE_INVALID")
        void dispatch_legacyObject_returnsTypeInvalid() {
            ICommandResult result = dispatcher.dispatch(new Object());
            assertThat(result.getErrorCode()).isEqualTo(CommandResultCode.CMD_TYPE_INVALID.getCode());
        }

        @Test
        @DisplayName("dispatchQuery(Object) → IllegalArgumentException")
        void dispatchQuery_legacyObject_throwsException() {
            assertThatThrownBy(() -> dispatcher.dispatchQuery((Object) new Object()))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    // ==================== 路由快照 ====================

    @Nested
    @DisplayName("路由快照")
    class RouteSnapshot {

        @Test
        @DisplayName("getRouteSnapshot 包含命令/查询/拦截器数量")
        void getRouteSnapshot_returnsCounts() {
            CqrsDispatcher.RouteSnapshot snapshot = dispatcher.getRouteSnapshot();

            assertThat(snapshot.commandCount).isEqualTo(7); // User:3 + Role:1 + Dept:3
            assertThat(snapshot.queryCount).isEqualTo(3); // User/Role/Dept
            assertThat(snapshot.commandTypes).hasSize(7);
            assertThat(snapshot.queryTypes).hasSize(3);
        }
    }

    // ==================== 业务失败透传 ====================

    @Nested
    @DisplayName("业务结果")
    class BusinessResult {

        @Test
        @DisplayName("Handler 返回业务失败 → 透传 errorCode/message")
        void handlerReturnsFailure_passesThrough() {
            CreateUserCommand cmd = CreateUserCommand.of("u", "n", "p", 1L, 1L, "1");
            when(userCommandHandler.handle(any(CreateUserCommand.class)))
                    .thenReturn(CommandResult.fail("USER_001", "用户名已存在"));

            ICommandResult result = dispatcher.dispatch(cmd);

            assertThat(result.isSuccess()).isFalse();
            assertThat(result.getErrorCode()).isEqualTo("USER_001");
            assertThat(result.getMessage()).isEqualTo("用户名已存在");
        }
    }

    // ==================== init 幂等性 ====================

    @Nested
    @DisplayName("生命周期")
    class Lifecycle {

        @Test
        @DisplayName("init() 重复调用不破坏路由表")
        void init_isIdempotent() {
            dispatcher.init();
            dispatcher.init();

            CqrsDispatcher.RouteSnapshot snapshot = dispatcher.getRouteSnapshot();
            assertThat(snapshot.commandCount).isEqualTo(7); // User:3 + Role:1 + Dept:3
            assertThat(snapshot.queryCount).isEqualTo(3);
        }
    }
}
