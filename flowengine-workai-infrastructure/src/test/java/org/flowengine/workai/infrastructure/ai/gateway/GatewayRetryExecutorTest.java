package org.flowengine.workai.infrastructure.ai.gateway;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.domain.error.WaErrorCode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 重试与退避策略单元测试（无真实等待、无网络）。
 */
@Tag("local")
class GatewayRetryExecutorTest {

    @Test
    void 可重试的429与5xx和连接失败会重试并在成功后返回() {
        List<Long> sleeps = new ArrayList<>();
        AtomicInteger calls = new AtomicInteger();
        GatewayRetryExecutor executor = new GatewayRetryExecutor(2, 100, 1000, 0.0, sleeps::add, () -> 0.5);
        String result = executor.execute(() -> {
            int n = calls.incrementAndGet();
            if (n == 1) {
                throw GatewayRetryableException.retryableStatus(429, "模型服务返回 429：too many", 0);
            }
            if (n == 2) {
                throw GatewayRetryableException.connectionFailure("连接模型服务失败：reset", null);
            }
            return "ok";
        }, () -> false);

        assertEquals("ok", result);
        assertEquals(3, calls.get());
        assertEquals(List.of(100L, 200L), sleeps);
    }

    @Test
    void 可重试错误耗尽最大重试次数后抛出上游错误() {
        List<Long> sleeps = new ArrayList<>();
        AtomicInteger calls = new AtomicInteger();
        GatewayRetryExecutor executor = new GatewayRetryExecutor(2, 50, 1000, 0.0, sleeps::add, () -> 0.5);
        WaChatException error = assertThrows(WaChatException.class, () -> executor.execute(() -> {
            calls.incrementAndGet();
            throw GatewayRetryableException.retryableStatus(503, "模型服务返回 503：busy", 0);
        }, () -> false));

        assertSame(WaErrorCode.AI_UPSTREAM_ERROR, error.code());
        assertEquals(3, calls.get(), "1 次首次调用 + 2 次重试");
        assertEquals(List.of(50L, 100L), sleeps);
    }

    @Test
    void 参数错误4xx不重试直接抛出() {
        List<Long> sleeps = new ArrayList<>();
        AtomicInteger calls = new AtomicInteger();
        GatewayRetryExecutor executor = new GatewayRetryExecutor(3, 100, 1000, 0.0, sleeps::add, () -> 0.5);
        WaChatException error = assertThrows(WaChatException.class, () -> executor.execute(() -> {
            calls.incrementAndGet();
            throw new WaChatException(WaErrorCode.AI_INVALID_REQUEST, "模型参数不合法");
        }, () -> false));

        assertSame(WaErrorCode.AI_INVALID_REQUEST, error.code());
        assertEquals(1, calls.get());
        assertTrue(sleeps.isEmpty(), "4xx 参数错误不得重试");
    }

    @Test
    void 指数退避含抖动且不超过退避上限() {
        GatewayRetryExecutor low = new GatewayRetryExecutor(5, 500, 8000, 0.2, ms -> { }, () -> 0.0);
        assertEquals(400L, low.backoffMs(0, 0), "500 * 0.8");
        assertEquals(800L, low.backoffMs(1, 0), "1000 * 0.8");
        assertEquals(1600L, low.backoffMs(2, 0), "2000 * 0.8");
        assertEquals(6400L, low.backoffMs(4, 0), "8000 * 0.8");
        assertEquals(6400L, low.backoffMs(5, 0), "指数封顶后仍不超过 maxBackoff");

        GatewayRetryExecutor high = new GatewayRetryExecutor(5, 500, 8000, 0.2, ms -> { }, () -> 1.0);
        assertEquals(600L, high.backoffMs(0, 0), "500 * 1.2");
        assertEquals(8000L, high.backoffMs(4, 0), "抖动后仍钳制在 maxBackoff");
        assertEquals(8000L, high.backoffMs(5, 0));

        GatewayRetryExecutor noJitter = new GatewayRetryExecutor(5, 500, 8000, 0.0, ms -> { }, () -> 0.37);
        assertEquals(500L, noJitter.backoffMs(0, 0));
        assertEquals(1000L, noJitter.backoffMs(1, 0));
        assertEquals(8000L, noJitter.backoffMs(4, 0));
        assertEquals(8000L, noJitter.backoffMs(0, 60_000), "Retry-After 也受上限约束");
    }

    @Test
    void 已取消的请求不进入重试() {
        List<Long> sleeps = new ArrayList<>();
        AtomicInteger calls = new AtomicInteger();
        GatewayRetryExecutor executor = new GatewayRetryExecutor(2, 100, 1000, 0.0, sleeps::add, () -> 0.5);
        WaChatException error = assertThrows(WaChatException.class, () -> executor.execute(() -> {
            calls.incrementAndGet();
            throw GatewayRetryableException.retryableStatus(429, "模型服务返回 429", 0);
        }, () -> true));

        assertSame(WaErrorCode.AI_ABORTED, error.code());
        assertEquals(0, calls.get());
        assertTrue(sleeps.isEmpty());
    }
}
