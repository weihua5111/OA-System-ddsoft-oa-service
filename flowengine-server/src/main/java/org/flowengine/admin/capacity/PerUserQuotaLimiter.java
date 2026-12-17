package org.flowengine.admin.capacity;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * L2 单用户配额：在途并发上限 + 令牌桶速率限制（按 userId 隔离）。
 *
 * <p>状态全部在节点内存，不产生 Redis 往返；用户量级（30000 在线）下仅占用数 MB。
 * 空闲状态由调度线程定期回收，且只在在途为 0 时移除，避免误删在途计数。</p>
 */
@Component
public class PerUserQuotaLimiter {

    /** 单次许可结果 */
    public enum Decision {
        /** 放行；请求结束后必须调用 {@link #release(Long)} */
        ALLOWED,
        /** 超过单用户在途并发上限 */
        CONCURRENCY,
        /** 超过单用户请求速率 */
        RATE
    }

    private static final class UserState {
        int inFlight;
        /** 令牌数；<0 表示尚未初始化，首次放行按 burst 填满 */
        double tokens = -1;
        long lastRefillNanos;
        volatile long lastAccessMs;
    }

    private final ConcurrentHashMap<Long, UserState> states = new ConcurrentHashMap<>();

    public Decision tryAcquire(Long userId, CapacityProperties.Tier tier) {
        return tryAcquire(userId, tier, System.nanoTime(), System.currentTimeMillis());
    }

    Decision tryAcquire(Long userId, CapacityProperties.Tier tier, long nowNanos, long nowMs) {
        if (userId == null || tier == null) {
            return Decision.ALLOWED;
        }
        UserState st = states.computeIfAbsent(userId, k -> new UserState());
        synchronized (st) {
            st.lastAccessMs = nowMs;
            int maxConcurrency = tier.getPerUserConcurrency();
            if (maxConcurrency > 0 && st.inFlight >= maxConcurrency) {
                return Decision.CONCURRENCY;
            }
            double rate = tier.getPerUserRatePerSecond();
            if (rate > 0) {
                double burst = Math.max(1d, rate);
                if (st.tokens < 0) {
                    st.tokens = burst;
                } else {
                    long elapsed = nowNanos - st.lastRefillNanos;
                    if (elapsed > 0) {
                        st.tokens = Math.min(burst, st.tokens + elapsed / 1_000_000_000d * rate);
                    }
                }
                st.lastRefillNanos = nowNanos;
                if (st.tokens < 1d) {
                    return Decision.RATE;
                }
                st.tokens -= 1d;
            }
            st.inFlight++;
            return Decision.ALLOWED;
        }
    }

    /** 释放一次许可（与 ALLOWED 的 tryAcquire 严格配对） */
    public void release(Long userId) {
        if (userId == null) {
            return;
        }
        UserState st = states.get(userId);
        if (st == null) {
            return;
        }
        synchronized (st) {
            if (st.inFlight > 0) {
                st.inFlight--;
            }
        }
    }

    /** 回收空闲用户状态：在途为 0 且空闲超过 idleMs */
    public void evictIdle(long idleMs) {
        long cut = System.currentTimeMillis() - idleMs;
        for (Map.Entry<Long, UserState> e : states.entrySet()) {
            UserState st = e.getValue();
            if (st.lastAccessMs >= cut) {
                continue;
            }
            synchronized (st) {
                if (st.inFlight == 0 && st.lastAccessMs < cut) {
                    states.remove(e.getKey(), st);
                }
            }
        }
    }

    int trackedUsers() {
        return states.size();
    }
}