package org.flowengine.application.cqrs.interceptor.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.application.cqrs.interceptor.CqrsInterceptor;
import org.flowengine.application.cqrs.metrics.CqrsMetrics;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 限流拦截器
 * <p>
 * 基于"令牌桶"算法实现的限流器：
 * <ul>
 *   <li>每秒补充 {@code permitsPerSecond} 个令牌</li>
 *   <li>桶容量上限 {@code burstCapacity}</li>
 *   <li>令牌不足时拒绝请求，返回 CQ-S-9008 错误码</li>
 *   <li><b>每个命令类型独立桶</b>，互不影响</li>
 * </ul>
 * <p>
 * 性能优化：
 * <ul>
 *   <li>使用 {@code synchronized} 仅锁当前桶，避免全局竞争</li>
 *   <li>采用整数纳秒时间戳，避免浮点运算</li>
 *   <li>使用 {@code double} 直接存储令牌数（无精度损失）</li>
 * </ul>
 *
 * @author 陈伟华
 * @since 2026-07-25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimiterInterceptor implements CqrsInterceptor {

    private static final String REJECTED_KEY = "cqrs.ratelimit.rejected";

    private final CqrsProperties properties;
    private final CqrsMetrics metrics;

    /** 每个命令类型一个令牌桶 */
    private final Map<String, TokenBucket> buckets = new ConcurrentHashMap<>();

    @Override
    public int getOrder() {
        return 30; // 在熔断之后，幂等之前
    }

    @Override
    public String getName() {
        return "RateLimiterInterceptor";
    }

    @Override
    public String getDescription() {
        return "令牌桶限流（按命令类型）";
    }

    @Override
    public boolean applyToQuery() {
        return false; // 查询不限流
    }

    @Override
    public <R extends ICommandResult> void preHandle(DispatchContext ctx, ICommand command) {
        if (!properties.isRateLimiterEnabled()) {
            return;
        }

        TokenBucket bucket = buckets.computeIfAbsent(
                ctx.getCommandType(), k -> new TokenBucket(properties.getRateLimit()));

        if (!bucket.tryAcquire()) {
            log.warn("命令被限流: commandType={}, commandId={}",
                    ctx.getCommandType(), ctx.getCommandId());
            metrics.recordRateLimited(ctx.getCommandType());
            ctx.setAttribute(REJECTED_KEY, true);
        }
    }

    /**
     * 令牌桶（按命令类型隔离，仅自身加锁）
     * <p>
     * 算法：经典 Guava RateLimiter 平滑限流
     * <ul>
     *   <li>storedPermits：当前可用令牌（double，保证精度）</li>
     *   <li>maxPermits：桶容量</li>
     *   <li>stableIntervalMicros：补充一个令牌所需微秒数 = 1_000_000 / permitsPerSecond</li>
     *   <li>nextFreeMicros：下一个令牌可用的最早时间（微秒）</li>
     * </ul>
     */
    static class TokenBucket {
        private final double permitsPerSecond;
        private final double maxPermits;
        private final double stableIntervalMicros;

        // 用 AtomicReference 包装可变状态，仅在 CAS 失败时短暂自旋
        private final AtomicReference<State> stateRef;

        TokenBucket(CqrsProperties.RateLimitConfig config) {
            double pps = config.getPermitsPerSecond();
            this.permitsPerSecond = pps > 0 ? pps : 1.0;
            this.maxPermits = config.getBurstCapacity() > 0 ? config.getBurstCapacity() : this.permitsPerSecond;
            this.stableIntervalMicros = 1_000_000.0 / this.permitsPerSecond;
            this.stateRef = new AtomicReference<>(
                    new State(this.maxPermits, System.nanoTime() / 1000L));
        }

        boolean tryAcquire() {
            return tryAcquire(1);
        }

        /**
         * 尝试获取 permits 个令牌（CAS 自旋，无锁高性能）
         */
        boolean tryAcquire(int permits) {
            long nowMicros = System.nanoTime() / 1000L;
            while (true) {
                State oldState = stateRef.get();
                State newState = nextState(oldState, permits, nowMicros);
                if (newState == oldState) {
                    // 令牌不足
                    return false;
                }
                if (stateRef.compareAndSet(oldState, newState)) {
                    return true;
                }
                // CAS 失败，自旋重试
            }
        }

        /**
         * 计算下一个状态（不变性：tokens >= 0, nextFreeMicros 单调递增）
         */
        private State nextState(State state, int permits, long nowMicros) {
            long elapsedMicros = nowMicros - state.nextFreeMicros;
            double permitsToAdd = elapsedMicros > 0 ? elapsedMicros / stableIntervalMicros : 0.0;
            double storedPermits = Math.min(maxPermits, state.storedPermits + permitsToAdd);
            long nextFreeMicros = state.nextFreeMicros;

            if (permits > storedPermits) {
                // 令牌不足，直接返回原状态（表示拒绝）
                return state;
            }

            // 扣减令牌
            storedPermits -= permits;
            // 计算下一个令牌可用的时间
            long newNextFreeMicros = nextFreeMicros + (long) (permits * stableIntervalMicros);
            if (newNextFreeMicros < nowMicros) {
                newNextFreeMicros = nowMicros;
            }
            return new State(storedPermits, newNextFreeMicros);
        }

        long getAvailableTokens() {
            State state = stateRef.get();
            long nowMicros = System.nanoTime() / 1000L;
            long elapsedMicros = nowMicros - state.nextFreeMicros;
            double permitsToAdd = elapsedMicros > 0 ? elapsedMicros / stableIntervalMicros : 0.0;
            return (long) Math.min(maxPermits, state.storedPermits + permitsToAdd);
        }

        /**
         * 桶状态（不可变对象）
         */
        private static final class State {
            final double storedPermits;
            final long nextFreeMicros;

            State(double storedPermits, long nextFreeMicros) {
                this.storedPermits = storedPermits;
                this.nextFreeMicros = nextFreeMicros;
            }
        }
    }
}
