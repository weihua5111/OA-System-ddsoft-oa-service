package org.flowengine.application.cqrs.interceptor.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.application.cqrs.interceptor.CqrsInterceptor;
import org.flowengine.application.cqrs.metrics.CqrsMetrics;
import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * 熔断拦截器
 * <p>
 * 实现简化的"滑动窗口 + 失败率"熔断器：
 * <ul>
 *   <li>CLOSED（关闭）：正常通过，记录成功/失败</li>
 *   <li>OPEN（开启）：直接拒绝，返回 CQ-S-9007 错误码</li>
 *   <li>HALF_OPEN（半开）：允许少量请求通过探测</li>
 * </ul>
 * <p>
 * 滑动窗口：每个命令类型独立维护一个计数器。
 *
 * @author 陈伟华
 * @since 2026-07-25
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CircuitBreakerInterceptor implements CqrsInterceptor {

    private static final String STATE_KEY = "cqrs.circuit.state";
    private static final String REJECTED_KEY = "cqrs.circuit.rejected";

    /** 熔断状态 */
    private enum State { CLOSED, OPEN, HALF_OPEN }

    private final CqrsProperties properties;
    private final CqrsMetrics metrics;

    /** 每个命令类型的熔断状态 */
    private final Map<String, BreakerState> breakers = new ConcurrentHashMap<>();

    @Override
    public int getOrder() {
        return 20; // 早期拦截（在事务、幂等之前）
    }

    @Override
    public String getName() {
        return "CircuitBreakerInterceptor";
    }

    @Override
    public String getDescription() {
        return "失败率阈值熔断（CLOSED/OPEN/HALF_OPEN）";
    }

    @Override
    public boolean applyToQuery() {
        return false; // 查询不熔断
    }

    @Override
    public <R extends ICommandResult> void preHandle(DispatchContext ctx, ICommand command) {
        if (!properties.isCircuitBreakerEnabled()) {
            return;
        }

        BreakerState breaker = breakers.computeIfAbsent(
                ctx.getCommandType(), k -> new BreakerState(properties.getCircuitBreaker()));

        State state = breaker.tryAcquire();
        if (state == State.OPEN) {
            log.warn("命令熔断中，拒绝执行: commandType={}", ctx.getCommandType());
            metrics.recordCircuitBroken(ctx.getCommandType());

            ctx.setAttribute(REJECTED_KEY, true);
        } else {
            ctx.setAttribute(STATE_KEY, state);
        }
    }

    @Override
    public <R extends ICommandResult> void postHandle(DispatchContext ctx, ICommand command, R result) {
        if (!properties.isCircuitBreakerEnabled()) {
            return;
        }

        BreakerState breaker = breakers.get(ctx.getCommandType());
        if (breaker == null) return;

        boolean success = result != null && result.isSuccess();
        breaker.record(success);

        if (breaker.shouldOpen()) {
            breaker.open();
            log.warn("熔断器打开: commandType={}, failureRate={}",
                    ctx.getCommandType(), breaker.getFailureRate());
        }
    }

    @Override
    public void afterCompletion(DispatchContext ctx, ICommand command, Throwable ex) {
        if (!properties.isCircuitBreakerEnabled()) {
            return;
        }

        if (ex != null) {
            BreakerState breaker = breakers.get(ctx.getCommandType());
            if (breaker != null) {
                breaker.record(false);
                if (breaker.shouldOpen()) {
                    breaker.open();
                }
            }
        }
    }

    /**
     * 熔断状态（滑动窗口）
     */
    static class BreakerState {
        private final CqrsProperties.CircuitBreakerConfig config;
        private volatile State state = State.CLOSED;
        private volatile long openAt = 0L;
        private final LongAdder totalCount = new LongAdder();
        private final LongAdder failureCount = new LongAdder();
        private final AtomicInteger halfOpenPermits = new AtomicInteger(0);

        BreakerState(CqrsProperties.CircuitBreakerConfig config) {
            this.config = config;
        }

        State tryAcquire() {
            State current = state;
            if (current == State.CLOSED) {
                return State.CLOSED;
            }
            if (current == State.OPEN) {
                long elapsed = System.currentTimeMillis() - openAt;
                if (elapsed >= config.getOpenDurationMs()) {
                    // 进入 HALF_OPEN
                    synchronized (this) {
                        if (state == State.OPEN) {
                            state = State.HALF_OPEN;
                            halfOpenPermits.set(config.getPermittedCallsInHalfOpen());
                            log.info("熔断器进入 HALF_OPEN: 探测 {} 个请求",
                                    config.getPermittedCallsInHalfOpen());
                        }
                    }
                    return state == State.HALF_OPEN ? tryAcquire() : State.OPEN;
                }
                return State.OPEN;
            }
            // HALF_OPEN
            int permits = halfOpenPermits.get();
            while (permits > 0) {
                if (halfOpenPermits.compareAndSet(permits, permits - 1)) {
                    return State.HALF_OPEN;
                }
                permits = halfOpenPermits.get();
            }
            return State.OPEN;
        }

        void record(boolean success) {
            totalCount.increment();
            if (!success) {
                failureCount.increment();
            }
        }

        boolean shouldOpen() {
            long total = totalCount.sum();
            if (total < config.getSlidingWindowSize()) {
                return false;
            }
            return getFailureRate() >= config.getFailureRateThreshold();
        }

        double getFailureRate() {
            long total = totalCount.sum();
            if (total == 0) return 0.0;
            return (double) failureCount.sum() / total;
        }

        void open() {
            synchronized (this) {
                state = State.OPEN;
                openAt = System.currentTimeMillis();
                totalCount.reset();
                failureCount.reset();
            }
        }

        void reset() {
            synchronized (this) {
                state = State.CLOSED;
                openAt = 0L;
                totalCount.reset();
                failureCount.reset();
                halfOpenPermits.set(0);
            }
        }
    }
}
