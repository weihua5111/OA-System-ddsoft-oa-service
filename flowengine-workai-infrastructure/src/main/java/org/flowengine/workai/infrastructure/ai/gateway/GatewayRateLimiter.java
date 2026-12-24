package org.flowengine.workai.infrastructure.ai.gateway;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 模型网关限流器：全局并发 + 单租户并发 + 全局 60 秒滑动窗口速率。
 *
 * <p>采用 fail-fast（tryAcquire 不阻塞），超限立即抛 {@link GatewayRateLimitException}，
 * 避免把请求线程堆在网关内部；调用方通过 try-with-resources 释放许可证。
 * 租户标识取当前登录租户，无法获取时归入 anonymous 桶（仍有并发上限）。
 */
@Component
public class GatewayRateLimiter {

    private static final long WINDOW_MS = 60_000L;
    static final String ANONYMOUS_TENANT = "anonymous";

    private final int maxConcurrent;
    private final int perTenantMaxConcurrent;
    private final int maxRequestsPerMinute;
    private final Semaphore concurrentPermits;
    private final ConcurrentHashMap<String, AtomicInteger> tenantInFlight = new ConcurrentHashMap<>();
    private final Deque<Long> requestTimestamps = new ArrayDeque<>();
    private final Object windowLock = new Object();
    private final LongSupplier clockMs;

    @Autowired
    public GatewayRateLimiter(WorkAiGatewayProperties props) {
        this(props, System::currentTimeMillis);
    }

    public GatewayRateLimiter(WorkAiGatewayProperties props, LongSupplier clockMs) {
        this.maxConcurrent = positive(props.getRateLimitMaxConcurrent(),
                WorkAiGatewayProperties.DEFAULT_RATE_LIMIT_MAX_CONCURRENT);
        this.perTenantMaxConcurrent = positive(props.getRateLimitPerTenantMaxConcurrent(),
                WorkAiGatewayProperties.DEFAULT_RATE_LIMIT_PER_TENANT_MAX_CONCURRENT);
        this.maxRequestsPerMinute = positive(props.getRateLimitMaxRequestsPerMinute(),
                WorkAiGatewayProperties.DEFAULT_RATE_LIMIT_MAX_REQUESTS_PER_MINUTE);
        this.concurrentPermits = new Semaphore(this.maxConcurrent);
        this.clockMs = clockMs != null ? clockMs : System::currentTimeMillis;
    }

    /** 按当前登录租户获取许可证（无登录上下文时归入 anonymous 桶） */
    public Lease acquireCurrentTenant() {
        return acquire(currentTenant());
    }

    public Lease acquire(String tenantKey) {
        String tenant = normalizeTenant(tenantKey);
        if (!concurrentPermits.tryAcquire()) {
            throw new GatewayRateLimitException(GatewayRateLimitException.Scope.CONCURRENCY,
                    "模型调用并发已达上限（" + maxConcurrent + "），请稍后重试");
        }
        boolean tenantAcquired = false;
        try {
            acquireTenant(tenant);
            tenantAcquired = true;
            acquireRate();
            return new Lease(tenant);
        } catch (RuntimeException e) {
            if (tenantAcquired) {
                releaseTenant(tenant);
            }
            concurrentPermits.release();
            throw e;
        }
    }

    private void acquireTenant(String tenant) {
        AtomicBoolean admitted = new AtomicBoolean(false);
        tenantInFlight.compute(tenant, (key, current) -> {
            AtomicInteger count = current == null ? new AtomicInteger() : current;
            if (count.get() < perTenantMaxConcurrent) {
                count.incrementAndGet();
                admitted.set(true);
            }
            return count;
        });
        if (!admitted.get()) {
            throw new GatewayRateLimitException(GatewayRateLimitException.Scope.CONCURRENCY,
                    "租户模型调用并发已达上限（" + perTenantMaxConcurrent + "），请稍后重试");
        }
    }

    private void releaseTenant(String tenant) {
        tenantInFlight.computeIfPresent(tenant, (key, count) -> count.decrementAndGet() <= 0 ? null : count);
    }

    private void acquireRate() {
        long now = clockMs.getAsLong();
        synchronized (windowLock) {
            prune(now);
            if (requestTimestamps.size() >= maxRequestsPerMinute) {
                throw new GatewayRateLimitException(GatewayRateLimitException.Scope.RATE,
                        "模型调用速率已达上限（" + maxRequestsPerMinute + " 次/分钟），请稍后重试");
            }
            requestTimestamps.addLast(now);
        }
    }

    private void prune(long now) {
        long cutoff = now - WINDOW_MS;
        while (!requestTimestamps.isEmpty() && requestTimestamps.peekFirst() <= cutoff) {
            requestTimestamps.pollFirst();
        }
    }

    private static String normalizeTenant(String tenantKey) {
        return tenantKey == null || tenantKey.isBlank() ? ANONYMOUS_TENANT : tenantKey;
    }

    private static String currentTenant() {
        try {
            if (LoginHelper.isLogin()) {
                String tenantId = LoginHelper.getTenantId();
                if (tenantId != null && !tenantId.isBlank()) {
                    return tenantId;
                }
            }
        } catch (Throwable ignored) {
            // 非请求线程/无 Sa-Token 上下文时归入 anonymous，不影响限流本身的兜底价值
        }
        return ANONYMOUS_TENANT;
    }

    private static int positive(int value, int fallback) {
        return value > 0 ? value : fallback;
    }

    /** 已占用的限流许可证，关闭时释放并发计数 */
    public final class Lease implements AutoCloseable {
        private final String tenant;
        private final AtomicBoolean closed = new AtomicBoolean(false);

        private Lease(String tenant) {
            this.tenant = tenant;
        }

        @Override
        public void close() {
            if (closed.compareAndSet(false, true)) {
                releaseTenant(tenant);
                concurrentPermits.release();
            }
        }
    }
}
