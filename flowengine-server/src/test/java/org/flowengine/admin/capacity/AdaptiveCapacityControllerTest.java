package org.flowengine.admin.capacity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 自适应并发控制核心契约：
 * 阶梯匹配、准入/归还、AIMD 乘性减/加性增/下界保护、阶梯上限夹取，以及 L1 过滤器 429 与异步归还。
 */
@Tag("dev")
@Tag("local")
class AdaptiveCapacityControllerTest {

    private CapacityProperties props;
    private OnlinePresenceTracker presence;
    private PerUserQuotaLimiter limiter;
    private AdaptiveCapacityController controller;

    @BeforeEach
    void setUp() {
        props = new CapacityProperties();
        props.setMinLimit(10);
        props.setMaxLimit(100);
        props.setTargetLatencyMs(300);
        props.setWindowSeconds(5);
        props.setMinSamples(20);
        props.setMaxErrorRate(0.02);
        props.setOnlineReportIntervalMs(600_000);
        props.setTiers(new ArrayList<>(List.of(
                new CapacityProperties.Tier(0, 100, 4, 10),
                new CapacityProperties.Tier(5, 60, 2, 5),
                new CapacityProperties.Tier(10, 40, 1, 2))));
        presence = new OnlinePresenceTracker(props);
        limiter = new PerUserQuotaLimiter();
        controller = new AdaptiveCapacityController(props, presence, limiter);
    }

    @Test
    void tierMatchesHighestThresholdAtOrBelowOnline() {
        assertEquals(100, controller.resolveTier(0).getMaxInFlight());
        assertEquals(100, controller.resolveTier(4).getMaxInFlight());
        assertEquals(60, controller.resolveTier(5).getMaxInFlight());
        assertEquals(60, controller.resolveTier(9).getMaxInFlight());
        assertEquals(40, controller.resolveTier(10).getMaxInFlight());
        assertEquals(40, controller.resolveTier(999_999).getMaxInFlight());

        props.setTiers(new ArrayList<>());
        assertEquals(100, controller.resolveTier(10_000).getMaxInFlight());
    }

    @Test
    void admissionRejectsAtLimitAndRecoversAfterRelease() {
        controller.tick(1_000);
        assertEquals(100, controller.currentLimit());

        for (int i = 0; i < 100; i++) {
            assertTrue(controller.tryAcquire(), "第 " + i + " 个名额应放行");
        }
        assertFalse(controller.tryAcquire());
        assertEquals(1, controller.rejectedTotal());

        controller.release(1_000_000L, false);
        assertEquals(99, controller.inFlight());
        assertTrue(controller.tryAcquire(), "释放一个名额后应重新放行一个");
        assertEquals(100, controller.inFlight());
        for (int i = 0; i < 100; i++) {
            controller.release(1_000_000L, false);
        }
        assertEquals(0, controller.inFlight());
        assertTrue(controller.tryAcquire());
    }

    @Test
    void highLatencyTriggersMultiplicativeDecrease() {
        controller.tick(1_000);
        assertEquals(100, controller.currentLimit());

        // 1 秒内 25 个 500ms 样本（均值 > 300ms 且样本数充足）
        for (int i = 0; i < 25; i++) {
            controller.record(2_000, 500_000_000L, false);
        }
        controller.tick(2_500);
        // floor(100 * 0.7) = 70
        assertEquals(70, controller.currentLimit());
    }

    @Test
    void highErrorRateTriggersMultiplicativeDecrease() {
        controller.tick(1_000);
        for (int i = 0; i < 25; i++) {
            controller.record(2_000, 10_000_000L, i < 2); // 2/25 = 8% > 2%，延迟很低
        }
        controller.tick(2_500);
        assertEquals(70, controller.currentLimit());
    }

    @Test
    void lowLatencyTriggersAdditiveIncreaseAndMidLatencyHolds() {
        controller.tick(1_000);
        for (int i = 0; i < 25; i++) {
            controller.record(2_000, 500_000_000L, false);
        }
        controller.tick(2_500);
        assertEquals(70, controller.currentLimit());

        // 窗口滑出旧样本：均值 100ms < 目标一半(150ms) → ceil(70*0.02)=2 → 72
        for (int i = 0; i < 25; i++) {
            controller.record(10_000, 100_000_000L, false);
        }
        controller.tick(10_500);
        assertEquals(72, controller.currentLimit());

        // 均值 200ms 处于 [150, 300] 区间 → 保持不动
        for (int i = 0; i < 25; i++) {
            controller.record(20_000, 200_000_000L, false);
        }
        controller.tick(20_500);
        assertEquals(72, controller.currentLimit());
    }

    @Test
    void decreaseNeverDropsBelowMinLimit() {
        controller.tick(1_000);
        long nowMs = 2_000;
        for (int round = 0; round < 8; round++) {
            for (int i = 0; i < 25; i++) {
                controller.record(nowMs, 900_000_000L, false);
            }
            controller.tick(nowMs + 500);
            nowMs += 6_000;
        }
        assertEquals(10, controller.currentLimit());
    }

    @Test
    void insufficientSamplesRampUpSlowlyTowardTierCap() {
        controller.tick(1_000);
        for (int i = 0; i < 25; i++) {
            controller.record(2_000, 500_000_000L, false);
        }
        controller.tick(2_500);
        assertEquals(70, controller.currentLimit());

        // 窗口已滑空，无样本 → 每秒 +1
        controller.tick(30_000);
        assertEquals(71, controller.currentLimit());
        controller.tick(30_500);
        assertEquals(71, controller.currentLimit(), "同一秒内重复 tick 未到间隔不应再涨");

        controller.tick(31_000);
        assertEquals(72, controller.currentLimit());
    }

    @Test
    void presenceCountsOnlineAndActiveWithoutRedis() {
        presence.touch(1L);
        presence.touch(2L);
        presence.touch(null);
        presence.refreshLocal();
        assertEquals(2, presence.onlineCount());
        assertEquals(2, presence.activeCount());
        assertEquals(2, presence.snapshot().online());
        assertEquals(2, presence.snapshot().active());
    }

    @Test
    void onlineTierClampsLimitDownAndDrivesPerUserTier() {
        for (long u = 1; u <= 5; u++) {
            presence.touch(u);
        }
        controller.tick(1_500);
        assertEquals(60, controller.currentLimit());
        assertEquals(2, controller.currentTier().getPerUserConcurrency());

        for (long u = 6; u <= 10; u++) {
            presence.touch(u);
        }
        controller.tick(2_500);
        assertEquals(40, controller.currentLimit());
        assertEquals(1, controller.currentTier().getPerUserConcurrency());
        assertEquals(40, controller.currentTierMaxInFlight());
    }

    // ==================== L1 过滤器 ====================

    private AdaptiveConcurrencyFilter filterWithLimitOne() {
        props.setMinLimit(1);
        props.setMaxLimit(1);
        props.setTiers(new ArrayList<>(List.of(new CapacityProperties.Tier(0, 1, 4, 10))));
        presence = new OnlinePresenceTracker(props);
        limiter = new PerUserQuotaLimiter();
        controller = new AdaptiveCapacityController(props, presence, limiter);
        AdaptiveConcurrencyFilter filter = new AdaptiveConcurrencyFilter(props, controller);
        filter.initPatterns();
        return filter;
    }

    @Test
    void filterRejectsWith429AndRetryAfterWhenSaturated() throws Exception {
        AdaptiveConcurrencyFilter filter = filterWithLimitOne();
        assertTrue(controller.tryAcquire()); // 占满唯一名额

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/biz/list");
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicInteger chainCalls = new AtomicInteger();
        FilterChain chain = (rq, rs) -> chainCalls.incrementAndGet();

        filter.doFilter(req, res, chain);

        assertEquals(0, chainCalls.get(), "被拒请求不得进入后续链路");
        assertEquals(429, res.getStatus());
        assertEquals("1", res.getHeader("Retry-After"));
        assertTrue(res.getContentAsString().contains("\"code\":429"));
        assertEquals(1, controller.rejectedTotal());
    }

    @Test
    void filterAllowsExcludedPathEvenWhenSaturated() throws Exception {
        AdaptiveConcurrencyFilter filter = filterWithLimitOne();
        assertTrue(controller.tryAcquire());

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/actuator/health");
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicInteger chainCalls = new AtomicInteger();
        filter.doFilter(req, res, (rq, rs) -> chainCalls.incrementAndGet());

        assertEquals(1, chainCalls.get());
        assertEquals(200, res.getStatus());
    }

    @Test
    void filterReleasesOnSuccessExceptionAndAsyncCompletion() throws Exception {
        AdaptiveConcurrencyFilter filter = filterWithLimitOne();

        // 同步成功：名额归还
        MockHttpServletRequest okReq = new MockHttpServletRequest("GET", "/api/ok");
        filter.doFilter(okReq, new MockHttpServletResponse(), (rq, rs) -> {
        });
        assertEquals(0, controller.inFlight());

        // 链路抛异常：仍归还且不重复扣减
        MockHttpServletRequest boomReq = new MockHttpServletRequest("GET", "/api/boom");
        assertThrows(ServletException.class, () -> filter.doFilter(boomReq, new MockHttpServletResponse(),
                (rq, rs) -> {
                    throw new ServletException("boom");
                }));
        assertEquals(0, controller.inFlight());

        // 异步请求：doFilter 返回后仍占名额，异步完成后归还
        MockHttpServletRequest asyncReq = new MockHttpServletRequest("GET", "/api/async");
        asyncReq.setAsyncSupported(true);
        MockHttpServletResponse asyncRes = new MockHttpServletResponse();
        filter.doFilter(asyncReq, asyncRes, (rq, rs) -> ((HttpServletRequest) rq).startAsync());
        assertEquals(1, controller.inFlight(), "异步进行中须继续占用名额");
        asyncReq.getAsyncContext().complete();
        assertEquals(0, controller.inFlight(), "异步完成后必须归还名额");
        asyncReq.getAsyncContext().complete(); // 再次 complete 不应重复归还
        assertEquals(0, controller.inFlight());
    }
}