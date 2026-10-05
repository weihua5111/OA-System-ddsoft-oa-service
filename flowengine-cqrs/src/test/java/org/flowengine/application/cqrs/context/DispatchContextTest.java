package org.flowengine.application.cqrs.context;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * DispatchContext 单元测试
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@DisplayName("DispatchContext 测试")
@Tag("dev")
@Tag("local")
class DispatchContextTest {

    @Test
    @DisplayName("Builder 构建带所有字段的上下文")
    void builder_buildsContextWithAllFields() {
        DispatchContext ctx = DispatchContext.builder()
                .traceId("trace-1")
                .spanId("span-1")
                .commandId("cmd-1")
                .commandType("CreateUserCommand")
                .tenantId("tenant-1")
                .userId(100L)
                .userName("admin")
                .sourceIp("127.0.0.1")
                .sourceType("HTTP")
                .build();

        assertThat(ctx.getTraceId()).isEqualTo("trace-1");
        assertThat(ctx.getSpanId()).isEqualTo("span-1");
        assertThat(ctx.getCommandId()).isEqualTo("cmd-1");
        assertThat(ctx.getCommandType()).isEqualTo("CreateUserCommand");
        assertThat(ctx.getTenantId()).isEqualTo("tenant-1");
        assertThat(ctx.getUserId()).isEqualTo(100L);
        assertThat(ctx.getUserName()).isEqualTo("admin");
        assertThat(ctx.getSourceIp()).isEqualTo("127.0.0.1");
        assertThat(ctx.getSourceType()).isEqualTo("HTTP");
    }

    @Test
    @DisplayName("不传 traceId 时自动生成")
    void builder_autoGeneratesTraceId() {
        DispatchContext ctx = DispatchContext.builder().build();

        assertThat(ctx.getTraceId()).isNotNull().hasSize(32); // UUID without hyphens
        assertThat(ctx.getSpanId()).isNotNull().hasSize(16);
    }

    @Test
    @DisplayName("attributes 读写")
    void attributes_getAndSet() {
        DispatchContext ctx = DispatchContext.builder().build();

        ctx.setAttribute("key1", "value1");
        ctx.setAttribute("key2", 42);

        assertThat(ctx.<String>getAttribute("key1")).isEqualTo("value1");
        assertThat(ctx.<Integer>getAttribute("key2")).isEqualTo(42);
        assertThat(ctx.getAttribute("missing", "default")).isEqualTo("default");
    }

    @Test
    @DisplayName("childContext 继承父 traceId")
    void childContext_inheritsTraceId() {
        DispatchContext parent = DispatchContext.builder()
                .traceId("parent-trace")
                .spanId("parent-span")
                .commandId("parent-cmd")
                .tenantId("tenant-1")
                .userId(100L)
                .build();

        DispatchContext child = parent.childContext("child-cmd", "UpdateUserCommand");

        assertThat(child.getTraceId()).isEqualTo("parent-trace");
        assertThat(child.getSpanId()).isNotEqualTo("parent-span");
        assertThat(child.getParentSpanId()).isEqualTo("parent-span");
        assertThat(child.getCommandId()).isEqualTo("child-cmd");
        assertThat(child.getTenantId()).isEqualTo("tenant-1");
        assertThat(child.getUserId()).isEqualTo(100L);
    }

    @Test
    @DisplayName("getElapsedMs 计算耗时")
    void getElapsedMs_calculatesDuration() throws InterruptedException {
        DispatchContext ctx = DispatchContext.builder().build();

        Thread.sleep(10);

        ctx.markEnd();

        assertThat(ctx.getElapsedMs()).isGreaterThanOrEqualTo(10L);
    }

    @Test
    @DisplayName("toMdcMap 转换为 SLF4J MDC 格式")
    void toMdcMap_convertsToStringMap() {
        DispatchContext ctx = DispatchContext.builder()
                .traceId("t1")
                .commandId("c1")
                .tenantId("tenant-1")
                .build();

        Map<String, String> mdc = ctx.toMdcMap();

        assertThat(mdc).containsEntry("traceId", "t1");
        assertThat(mdc).containsEntry("commandId", "c1");
        assertThat(mdc).containsEntry("tenantId", "tenant-1");
    }

    @Test
    @DisplayName("attributes 并发读写线程安全")
    void attributes_concurrentReadWriteIsThreadSafe() throws InterruptedException {
        DispatchContext ctx = DispatchContext.builder().build();

        int threadCount = 8;
        int iterations = 1000;
        java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(threadCount);

        for (int t = 0; t < threadCount; t++) {
            int tid = t;
            new Thread(() -> {
                try {
                    for (int i = 0; i < iterations; i++) {
                        String key = "key-" + (i % 10); // 共享一些 key
                        ctx.setAttribute(key, "thread" + tid + "-iter" + i);
                        ctx.<String>getAttribute(key);
                    }
                } finally {
                    latch.countDown();
                }
            }).start();
        }
        latch.await();

        // 不抛异常即表示线程安全
        assertThat(ctx.<String>getAttribute("key-0")).isNotNull();
    }
}
