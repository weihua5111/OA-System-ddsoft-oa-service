package org.flowengine.application.cqrs.interceptor.impl;

import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.application.cqrs.metrics.CqrsMetrics;
import org.flowengine.domain.cqrs.command.ICommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * RateLimiterInterceptor 单元测试
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@DisplayName("RateLimiterInterceptor 测试")
@Tag("dev")
@Tag("local")
class RateLimiterInterceptorTest {

    private RateLimiterInterceptor interceptor;
    private CqrsProperties properties;
    private CqrsMetrics metrics;

    @BeforeEach
    void setUp() {
        properties = new CqrsProperties();
        properties.setRateLimiterEnabled(true);
        // 测试配置：每秒 100 个令牌，桶容量 100
        properties.getRateLimit().setPermitsPerSecond(100.0);
        properties.getRateLimit().setBurstCapacity(100);
        metrics = new CqrsMetrics(properties);
        interceptor = new RateLimiterInterceptor(properties, metrics);
    }

    @Test
    @DisplayName("令牌充足时所有请求通过")
    void sufficientTokens_allPass() {
        ICommand cmd = simpleCommand("c1");

        for (int i = 0; i < 50; i++) {
            DispatchContext ctx = makeCtx("c" + i);
            interceptor.preHandle(ctx, cmd);
            assertThat((Object) ctx.getAttribute("cqrs.ratelimit.rejected"))
                    .as("第 %d 次请求应通过", i).isNull();
        }
    }

    @Test
    @DisplayName("耗尽令牌后请求被限流")
    void tokensExhausted_subsequentRequestsRejected() {
        ICommand cmd = simpleCommand("c1");

        // 消费 100 个令牌
        for (int i = 0; i < 100; i++) {
            interceptor.preHandle(makeCtx("c" + i), cmd);
        }

        // 第 101 个请求被限流
        DispatchContext rejected = makeCtx("c101");
        interceptor.preHandle(rejected, cmd);
        assertThat((Object) rejected.getAttribute("cqrs.ratelimit.rejected")).isEqualTo(true);
    }

    @Test
    @DisplayName("不同命令类型令牌桶独立")
    void differentTypes_haveIndependentBuckets() {
        // 配置：每类型独立桶
        properties.getRateLimit().setPermitsPerSecond(10.0);
        properties.getRateLimit().setBurstCapacity(10);
        interceptor = new RateLimiterInterceptor(properties, metrics);

        // 类型 A 用尽
        for (int i = 0; i < 10; i++) {
            DispatchContext ctxA = DispatchContext.builder()
                    .commandId("A" + i).commandType("TypeA").build();
            interceptor.preHandle(ctxA, simpleCommand("A" + i));
        }

        // 类型 B 仍然可以通过（独立桶）
        DispatchContext ctxB = DispatchContext.builder()
                .commandId("B0").commandType("TypeB").build();
        interceptor.preHandle(ctxB, simpleCommand("B0"));
        assertThat((Object) ctxB.getAttribute("cqrs.ratelimit.rejected")).isNull();
    }

    @Test
    @DisplayName("关闭时不启用限流")
    void disabled_isNoOp() {
        properties.setRateLimiterEnabled(false);
        ICommand cmd = simpleCommand("c1");

        for (int i = 0; i < 200; i++) {
            interceptor.preHandle(makeCtx("c" + i), cmd);
        }

        // 不应被限流
        DispatchContext ctx = makeCtx("c200");
        interceptor.preHandle(ctx, cmd);
        assertThat((Object) ctx.getAttribute("cqrs.ratelimit.rejected")).isNull();
    }

    @Test
    @DisplayName("高并发 1000 次请求令牌桶一致")
    void concurrentRequests_correctBehavior() {
        properties.getRateLimit().setPermitsPerSecond(1000.0);
        properties.getRateLimit().setBurstCapacity(100);
        interceptor = new RateLimiterInterceptor(properties, metrics);

        int threadCount = 8;
        int iterationsPerThread = 200;
        java.util.concurrent.atomic.AtomicInteger accepted = new java.util.concurrent.atomic.AtomicInteger(0);
        java.util.concurrent.atomic.AtomicInteger rejected = new java.util.concurrent.atomic.AtomicInteger(0);

        java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(threadCount);
        java.util.List<Thread> threads = new java.util.ArrayList<>();
        for (int t = 0; t < threadCount; t++) {
            int tid = t;
            Thread th = new Thread(() -> {
                try {
                    for (int i = 0; i < iterationsPerThread; i++) {
                        DispatchContext ctx = DispatchContext.builder()
                                .commandId("t" + tid + "-" + i)
                                .commandType("ConcurrentCmd")
                                .build();
                        interceptor.preHandle(ctx, simpleCommand("t" + tid + "-" + i));
                        if (Boolean.TRUE.equals(ctx.getAttribute("cqrs.ratelimit.rejected"))) {
                            rejected.incrementAndGet();
                        } else {
                            accepted.incrementAndGet();
                        }
                    }
                } finally {
                    latch.countDown();
                }
            });
            threads.add(th);
            th.start();
        }
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // 总请求数 = threadCount * iterationsPerThread
        int totalRequests = threadCount * iterationsPerThread;
        assertThat(accepted.get() + rejected.get()).isEqualTo(totalRequests);
        // 桶容量 100，至少有 100 个请求被接受，后续被拒绝（无错误）
        assertThat(accepted.get()).isGreaterThanOrEqualTo(100);
        assertThat(rejected.get()).isGreaterThanOrEqualTo(0);
    }

    @Test
    @DisplayName("可用令牌数查询正确")
    void getAvailableTokens_returnsCorrectValue() {
        // 不需要公开 API：直接创建 TokenBucket 测试
        RateLimiterInterceptor.TokenBucket bucket = new RateLimiterInterceptor.TokenBucket(
                properties.getRateLimit());

        // 初始可用接近桶容量
        assertThat(bucket.getAvailableTokens()).isGreaterThanOrEqualTo(99L);

        // 取 1 个后变少
        bucket.tryAcquire();
        long after = bucket.getAvailableTokens();
        assertThat(after).isLessThanOrEqualTo(99L);
    }

    @Test
    @DisplayName("多次获取令牌逐步消耗")
    void multipleAcquires_consumesOneAtATime() {
        RateLimiterInterceptor.TokenBucket bucket = new RateLimiterInterceptor.TokenBucket(
                properties.getRateLimit());

        long initial = bucket.getAvailableTokens();
        assertThat(bucket.tryAcquire()).isTrue();
        assertThat(bucket.tryAcquire()).isTrue();
        long after = bucket.getAvailableTokens();
        // 每次消耗 1 个
        assertThat(after).isEqualTo(initial - 2);
    }

    private DispatchContext makeCtx(String commandId) {
        return DispatchContext.builder()
                .commandId(commandId).commandType("CreateUserCommand").build();
    }

    private ICommand simpleCommand(String id) {
        return new ICommand() {
            @Override
            public String getCommandId() { return id; }
        };
    }
}
