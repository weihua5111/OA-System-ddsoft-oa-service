package org.flowengine.admin.capacity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 单用户配额（L2）契约：在途并发上限、令牌桶速率、突发容量封顶与空闲回收。
 */
@Tag("dev")
@Tag("local")
class PerUserQuotaLimiterTest {

    private static final long SEC = 1_000_000_000L;

    @Test
    void enforcesPerUserConcurrencyLimit() {
        PerUserQuotaLimiter limiter = new PerUserQuotaLimiter();
        CapacityProperties.Tier tier = new CapacityProperties.Tier(0, 100, 2, 0);

        assertEquals(PerUserQuotaLimiter.Decision.ALLOWED, limiter.tryAcquire(7L, tier, 0, 0));
        assertEquals(PerUserQuotaLimiter.Decision.ALLOWED, limiter.tryAcquire(7L, tier, 0, 0));
        assertEquals(PerUserQuotaLimiter.Decision.CONCURRENCY, limiter.tryAcquire(7L, tier, 0, 0));
        // 其他用户不受影响
        assertEquals(PerUserQuotaLimiter.Decision.ALLOWED, limiter.tryAcquire(8L, tier, 0, 0));

        limiter.release(7L);
        assertEquals(PerUserQuotaLimiter.Decision.ALLOWED, limiter.tryAcquire(7L, tier, 0, 0));
    }

    @Test
    void tokenBucketAllowsBurstAndRefillsAtConfiguredRate() {
        PerUserQuotaLimiter limiter = new PerUserQuotaLimiter();
        // 速率 2/s，突发容量 = 2，不限并发
        CapacityProperties.Tier tier = new CapacityProperties.Tier(0, 100, 0, 2);

        assertEquals(PerUserQuotaLimiter.Decision.ALLOWED, limiter.tryAcquire(1L, tier, 0, 0));
        assertEquals(PerUserQuotaLimiter.Decision.ALLOWED, limiter.tryAcquire(1L, tier, 0, 0));
        assertEquals(PerUserQuotaLimiter.Decision.RATE, limiter.tryAcquire(1L, tier, 0, 0));

        // 500ms 补 1 个令牌
        assertEquals(PerUserQuotaLimiter.Decision.ALLOWED, limiter.tryAcquire(1L, tier, 500_000_000L, 500));
        // 长时间空闲也只补到 burst=2，不会攒出无限额度
        assertEquals(PerUserQuotaLimiter.Decision.ALLOWED, limiter.tryAcquire(1L, tier, 60 * SEC, 60_000));
        assertEquals(PerUserQuotaLimiter.Decision.ALLOWED, limiter.tryAcquire(1L, tier, 60 * SEC, 60_000));
        assertEquals(PerUserQuotaLimiter.Decision.RATE, limiter.tryAcquire(1L, tier, 60 * SEC, 60_000));
    }

    @Test
    void rateRejectionDoesNotConsumeConcurrencyAndViceVersa() {
        PerUserQuotaLimiter limiter = new PerUserQuotaLimiter();
        CapacityProperties.Tier tier = new CapacityProperties.Tier(0, 100, 1, 0.5);

        assertEquals(PerUserQuotaLimiter.Decision.ALLOWED, limiter.tryAcquire(2L, tier, 0, 0));
        // 并发已满 → CONCURRENCY，且不消耗令牌、不推进补令牌时间
        assertEquals(PerUserQuotaLimiter.Decision.CONCURRENCY, limiter.tryAcquire(2L, tier, 1 * SEC, 1_000));
        limiter.release(2L);
        // 1 秒后补充 0.5 → 共 0.5 < 1 → RATE
        assertEquals(PerUserQuotaLimiter.Decision.RATE, limiter.tryAcquire(2L, tier, 1 * SEC, 1_000));
        // 再 1 秒 → 1.0 → 放行
        assertEquals(PerUserQuotaLimiter.Decision.ALLOWED, limiter.tryAcquire(2L, tier, 2 * SEC, 2_000));
    }

    @Test
    void evictsOnlyIdleUsersWithNoInFlight() {
        PerUserQuotaLimiter limiter = new PerUserQuotaLimiter();
        CapacityProperties.Tier tier = new CapacityProperties.Tier(0, 100, 4, 0);

        limiter.tryAcquire(1L, tier, 0, 0);
        limiter.release(1L);
        limiter.tryAcquire(2L, tier, 0, 0); // 2 号仍在途，不可回收
        assertEquals(2, limiter.trackedUsers());

        limiter.evictIdle(1_000L);
        assertEquals(1, limiter.trackedUsers());
        // 释放仍正常工作
        limiter.release(2L);
        limiter.release(2L); // 多余释放不产生负数
        limiter.evictIdle(1_000L);
        assertEquals(0, limiter.trackedUsers());
    }

    @Test
    void anonymousUserOrMissingTierIsAlwaysAllowed() {
        PerUserQuotaLimiter limiter = new PerUserQuotaLimiter();
        assertEquals(PerUserQuotaLimiter.Decision.ALLOWED, limiter.tryAcquire(null, null, 0, 0));
        limiter.release(null);
        assertEquals(0, limiter.trackedUsers());
    }
}