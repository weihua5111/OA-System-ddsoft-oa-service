package org.flowengine.application.cqrs.interceptor.impl;

import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.application.cqrs.metrics.CqrsMetrics;
import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * MetricsInterceptor 单元测试
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@DisplayName("MetricsInterceptor 测试")
@Tag("dev")
@Tag("local")
class MetricsInterceptorTest {

    private MetricsInterceptor interceptor;
    private CqrsMetrics metrics;

    @BeforeEach
    void setUp() {
        metrics = new CqrsMetrics(new CqrsProperties());
        interceptor = new MetricsInterceptor(metrics);
    }

    @Test
    @DisplayName("preHandle 记录开始 + 在 ctx 设置开始时间")
    void preHandle_recordsStart() {
        DispatchContext ctx = DispatchContext.builder()
                .commandId("c1").commandType("CreateUserCommand").build();
        ICommand cmd = simpleCommand("c1");

        interceptor.preHandle(ctx, cmd);

        assertThat(ctx.<Long>getAttribute("cqrs_start_time_ns")).isNotNull();
        assertThat(metrics.snapshot().commandCount).isEqualTo(1);
    }

    @Test
    @DisplayName("postHandle 记录完成 + 计算耗时")
    void postHandle_recordsCompletion() throws InterruptedException {
        DispatchContext ctx = DispatchContext.builder()
                .commandId("c1").commandType("CreateUserCommand").build();
        ICommand cmd = simpleCommand("c1");

        interceptor.preHandle(ctx, cmd);
        Thread.sleep(10);
        interceptor.postHandle(ctx, cmd, CommandResult.ok("ok"));

        CqrsMetrics.Snapshot snap = metrics.snapshot();
        assertThat(snap.successCount).isEqualTo(1);
        assertThat(snap.statsByType.get("CreateUserCommand").count).isEqualTo(1);
    }

    @Test
    @DisplayName("失败结果记录到 errorCode 分布")
    void postHandle_recordsFailure() {
        DispatchContext ctx = DispatchContext.builder()
                .commandId("c1").commandType("CreateUserCommand").build();
        ICommand cmd = simpleCommand("c1");

        interceptor.preHandle(ctx, cmd);
        interceptor.postHandle(ctx, cmd, CommandResult.fail("USER_001", "用户名已存在"));

        CqrsMetrics.Snapshot snap = metrics.snapshot();
        assertThat(snap.failureCount).isEqualTo(1);
        assertThat(snap.failuresByErrorCode).containsEntry("USER_001", 1L);
    }

    @Test
    @DisplayName("afterCompletion 在异常时补一次完成记录")
    void afterCompletion_recordsOnException() {
        DispatchContext ctx = DispatchContext.builder()
                .commandId("c1").commandType("CreateUserCommand").build();
        ICommand cmd = simpleCommand("c1");

        interceptor.preHandle(ctx, cmd);
        interceptor.afterCompletion(ctx, cmd, new RuntimeException("异常"));

        assertThat(metrics.snapshot().failureCount).isEqualTo(1);
    }

    private ICommand simpleCommand(String id) {
        return new ICommand() {
            @Override
            public String getCommandId() { return id; }
        };
    }
}
