package org.flowengine.workai.infrastructure.ai.gateway;

import java.util.concurrent.atomic.AtomicLong;

import org.flowengine.workai.domain.error.WaErrorCode;
import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 限流器单元测试：并发上限按租户/全局、速率滑动窗口、异常可识别（AI_BUSY）。
 */
@Tag("local")
class GatewayRateLimiterTest {

    private static WorkAiGatewayProperties props(int maxConcurrent, int perTenant, int perMinute) {
        WorkAiGatewayProperties props = new WorkAiGatewayProperties();
        props.setRateLimitMaxConcurrent(maxConcurrent);
        props.setRateLimitPerTenantMaxConcurrent(perTenant);
        props.setRateLimitMaxRequestsPerMinute(perMinute);
        return props;
    }

    @Test
    void 单租户并发超限时抛出可识别的AI_BUSY异常_释放后可再次获取() {
        GatewayRateLimiter limiter = new GatewayRateLimiter(props(4, 1, 100), () -> 1000L);
        GatewayRateLimiter.Lease first = limiter.acquire("tenant-a");

        GatewayRateLimitException error = assertThrows(GatewayRateLimitException.class,
                () -> limiter.acquire("tenant-a"));
        assertSame(WaErrorCode.AI_BUSY, error.code());
        assertEquals(GatewayRateLimitException.Scope.CONCURRENCY, error.scope());
        assertTrue(error.getMessage().contains("并发"), "异常消息需明确指出并发超限");

        GatewayRateLimiter.Lease otherTenant = assertDoesNotThrow(() -> limiter.acquire("tenant-b"));
        first.close();
        GatewayRateLimiter.Lease again = assertDoesNotThrow(() -> limiter.acquire("tenant-a"));
        otherTenant.close();
        again.close();
    }

    @Test
    void 全局并发超限时即使不同租户也会拒绝() {
        GatewayRateLimiter limiter = new GatewayRateLimiter(props(1, 5, 100), () -> 1000L);
        GatewayRateLimiter.Lease lease = limiter.acquire("tenant-a");
        GatewayRateLimitException error = assertThrows(GatewayRateLimitException.class,
                () -> limiter.acquire("tenant-b"));
        assertEquals(GatewayRateLimitException.Scope.CONCURRENCY, error.scope());
        lease.close();
        assertDoesNotThrow(() -> limiter.acquire("tenant-b").close());
    }

    @Test
    void 限速窗口内超限抛AI_BUSY_窗口滑过后恢复() {
        AtomicLong clock = new AtomicLong(60_000L);
        GatewayRateLimiter limiter = new GatewayRateLimiter(props(10, 10, 2), clock::get);
        limiter.acquire("tenant-a").close();
        limiter.acquire("tenant-a").close();

        GatewayRateLimitException error = assertThrows(GatewayRateLimitException.class,
                () -> limiter.acquire("tenant-a"));
        assertSame(WaErrorCode.AI_BUSY, error.code());
        assertEquals(GatewayRateLimitException.Scope.RATE, error.scope());

        clock.addAndGet(60_001L);
        assertDoesNotThrow(() -> limiter.acquire("tenant-a").close());
    }
}
