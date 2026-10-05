package org.flowengine.application.cqrs.interceptor.impl;

import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.flowengine.domain.cqrs.query.IQuery;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * LoggingInterceptor 单元测试
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@DisplayName("LoggingInterceptor 测试")
@Tag("dev")
@Tag("local")
class LoggingInterceptorTest {

    private LoggingInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new LoggingInterceptor();
        MDC.clear();
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    @DisplayName("preHandle 注入 MDC：traceId/commandId/commandType/tenantId/userId")
    void preHandle_injectsMdc() {
        DispatchContext ctx = DispatchContext.builder()
                .traceId("trace-1")
                .commandId("cmd-1")
                .commandType("CreateUserCommand")
                .tenantId("tenant-1")
                .userId(100L)
                .build();
        ICommand cmd = simpleCommand("cmd-1");

        interceptor.preHandle(ctx, cmd);

        assertThat(MDC.get("traceId")).isEqualTo("trace-1");
        assertThat(MDC.get("commandId")).isEqualTo("cmd-1");
        assertThat(MDC.get("commandType")).isEqualTo("CreateUserCommand");
        assertThat(MDC.get("tenantId")).isEqualTo("tenant-1");
        assertThat(MDC.get("userId")).isEqualTo("100");
    }

    @Test
    @DisplayName("afterCompletion 清理 MDC")
    void afterCompletion_clearsMdc() {
        MDC.put("traceId", "leaked-1");
        MDC.put("userId", "leaked-2");

        DispatchContext ctx = DispatchContext.builder().commandId("cmd-1").build();
        ICommand cmd = simpleCommand("cmd-1");

        interceptor.afterCompletion(ctx, cmd, null);

        assertThat(MDC.get("traceId")).isNull();
        assertThat(MDC.get("userId")).isNull();
    }

    @Test
    @DisplayName("getOrder 是最早之一")
    void getOrder_earliest() {
        assertThat(interceptor.getOrder()).isLessThan(-1000);
    }

    @Test
    @DisplayName("getName 与 description 非空")
    void nameAndDescription_notEmpty() {
        assertThat(interceptor.getName()).isEqualTo("LoggingInterceptor");
        assertThat(interceptor.getDescription()).isNotEmpty();
    }

    @Test
    @DisplayName("preQueryHandle 同样注入 MDC")
    void preQueryHandle_injectsMdc() {
        DispatchContext ctx = DispatchContext.builder()
                .traceId("trace-q")
                .commandType("UserQuery")
                .build();

        interceptor.preQueryHandle(ctx, simpleQuery());

        assertThat(MDC.get("traceId")).isEqualTo("trace-q");
    }

    private ICommand simpleCommand(String id) {
        return new ICommand() {
            @Override
            public String getCommandId() { return id; }
        };
    }

    private IQuery simpleQuery() {
        return new IQuery() {};
    }
}
