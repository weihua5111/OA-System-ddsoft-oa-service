package org.flowengine.application.cqrs.interceptor.impl;

import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.application.cqrs.metrics.CqrsMetrics;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CircuitBreakerInterceptor 单元测试
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@DisplayName("CircuitBreakerInterceptor 测试")
@Tag("dev")
@Tag("local")
class CircuitBreakerInterceptorTest {

    private CircuitBreakerInterceptor interceptor;
    private CqrsProperties properties;
    private CqrsMetrics metrics;

    @BeforeEach
    void setUp() {
        properties = new CqrsProperties();
        properties.setCircuitBreakerEnabled(true);
        // 调小窗口，方便测试
        properties.getCircuitBreaker().setSlidingWindowSize(5);
        properties.getCircuitBreaker().setFailureRateThreshold(0.5);
        properties.getCircuitBreaker().setOpenDurationMs(1000);
        metrics = new CqrsMetrics(properties);
        interceptor = new CircuitBreakerInterceptor(properties, metrics);
    }

    @Test
    @DisplayName("CLOSED 状态：失败次数未达阈值不熔断")
    void closedState_underThreshold_noBreaker() {
        DispatchContext ctx = makeCtx();
        ICommand cmd = simpleCommand("c1");

        for (int i = 0; i < 3; i++) {
            interceptor.preHandle(ctx, cmd);
            interceptor.postHandle(ctx, cmd, failed("ERR"));
        }

        // 触发器还没打开（窗口大小 5，失败 3 不足阈值）
        assertThat((Object) ctx.getAttribute("cqrs.circuit.rejected")).isNull();
    }

    @Test
    @DisplayName("失败率达到阈值 → 熔断器打开")
    void failureRateReached_opensBreaker() {
        DispatchContext ctx = makeCtx();
        ICommand cmd = simpleCommand("c1");

        // 5 次调用，4 次失败（80% > 50% 阈值）
        for (int i = 0; i < 5; i++) {
            interceptor.preHandle(ctx, cmd);
            interceptor.postHandle(ctx, cmd, i < 4 ? failed("ERR") : success("ok"));
        }

        // 下一次调用应被熔断
        DispatchContext next = makeCtx();
        interceptor.preHandle(next, cmd);
        assertThat((Object) next.getAttribute("cqrs.circuit.rejected")).isEqualTo(true);
    }

    @Test
    @DisplayName("applyToQuery 默认 false（查询不熔断）")
    void applyToQuery_isFalse() {
        assertThat(interceptor.applyToQuery()).isFalse();
    }

    @Test
    @DisplayName("关闭时不启用熔断")
    void disabled_isNoOp() {
        properties.setCircuitBreakerEnabled(false);
        DispatchContext ctx = makeCtx();
        ICommand cmd = simpleCommand("c1");

        interceptor.preHandle(ctx, cmd);
        interceptor.postHandle(ctx, cmd, failed("ERR"));

        assertThat((Object) ctx.getAttribute("cqrs.circuit.rejected")).isNull();
    }

    private DispatchContext makeCtx() {
        return DispatchContext.builder()
                .commandId("c1").commandType("CreateUserCommand").build();
    }

    private ICommand simpleCommand(String id) {
        return new ICommand() {
            @Override
            public String getCommandId() { return id; }
        };
    }

    private org.flowengine.domain.cqrs.command.CommandResult success(String msg) {
        return org.flowengine.domain.cqrs.command.CommandResult.ok(msg);
    }

    private org.flowengine.domain.cqrs.command.CommandResult failed(String code) {
        return org.flowengine.domain.cqrs.command.CommandResult.fail(code, "msg");
    }
}
