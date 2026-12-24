package org.flowengine.workai.infrastructure.ai.gateway;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.workai.domain.error.WaChatException;
import org.flowengine.workai.infrastructure.config.WorkAiGatewayProperties;

/**
 * 重试执行器：仅对 {@link GatewayRetryableException}（连接失败 / 429 / 5xx）做指数退避重试，
 * 其余异常（4xx 参数错误、超时、取消）立即冒泡，不重试。
 *
 * <p>退避延迟 = {@code min(maxBackoff, initial * 2^retryIndex)}，再叠加 ±jitterRatio 抖动，
 * 最终仍钳制在 maxBackoff 以内；服务端返回 Retry-After 时取较大值（同样受上限约束）。
 * 随机源与 sleep 均可注入，单测不产生真实等待与网络调用。
 */
@Slf4j
public class GatewayRetryExecutor {

    /** 防止误配把重试次数放大成无限循环 */
    public static final int MAX_ALLOWED_RETRIES = 10;

    @FunctionalInterface
    public interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    private final int maxRetries;
    private final long initialBackoffMs;
    private final long maxBackoffMs;
    private final double jitterRatio;
    private final Sleeper sleeper;
    private final DoubleSupplier random;

    public GatewayRetryExecutor(int maxRetries, long initialBackoffMs, long maxBackoffMs, double jitterRatio,
                                Sleeper sleeper, DoubleSupplier random) {
        this.maxRetries = Math.max(0, Math.min(MAX_ALLOWED_RETRIES, maxRetries));
        this.initialBackoffMs = initialBackoffMs > 0
                ? initialBackoffMs
                : WorkAiGatewayProperties.DEFAULT_RETRY_INITIAL_BACKOFF_MS;
        long max = maxBackoffMs > 0 ? maxBackoffMs : WorkAiGatewayProperties.DEFAULT_RETRY_MAX_BACKOFF_MS;
        this.maxBackoffMs = Math.max(this.initialBackoffMs, max);
        this.jitterRatio = Math.max(0d, Math.min(1d, jitterRatio));
        this.sleeper = sleeper != null ? sleeper : Thread::sleep;
        this.random = random != null ? random : () -> ThreadLocalRandom.current().nextDouble();
    }

    public static GatewayRetryExecutor from(WorkAiGatewayProperties props) {
        return new GatewayRetryExecutor(
                props.getRetryMaxRetries(),
                props.getRetryInitialBackoffMs(),
                props.getRetryMaxBackoffMs(),
                props.getRetryJitterRatio(),
                Thread::sleep,
                null);
    }

    public int maxRetries() {
        return maxRetries;
    }

    /** 第 retryIndex 次重试（从 0 开始）的等待毫秒数 */
    public long backoffMs(int retryIndex, long retryAfterMs) {
        int index = Math.max(0, Math.min(retryIndex, 30));
        double exponential = initialBackoffMs * Math.pow(2d, index);
        double capped = Math.min(maxBackoffMs, exponential);
        double rand = clamp01(random.getAsDouble());
        double factor = 1d - jitterRatio + (2d * jitterRatio * rand);
        long delay = Math.max(0L, Math.round(capped * factor));
        delay = Math.min(maxBackoffMs, delay);
        if (retryAfterMs > 0) {
            delay = Math.max(delay, Math.min(maxBackoffMs, retryAfterMs));
        }
        return delay;
    }

    public <T> T execute(Supplier<T> action, BooleanSupplier cancelled) {
        BooleanSupplier cancel = cancelled != null ? cancelled : () -> false;
        GatewayRetryableException last = null;
        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            if (cancel.getAsBoolean()) {
                throw WaChatException.aborted();
            }
            try {
                return action.get();
            } catch (GatewayRetryableException e) {
                last = e;
                if (attempt >= maxRetries) {
                    break;
                }
                if (cancel.getAsBoolean()) {
                    throw WaChatException.aborted();
                }
                long delay = backoffMs(attempt, e.retryAfterMs());
                log.warn("[WorkAi] 模型调用可重试失败，第 {}/{} 次重试将在 {}ms 后进行：{}",
                        attempt + 1, maxRetries, delay, e.getMessage());
                try {
                    sleeper.sleep(delay);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw WaChatException.aborted();
                }
            }
        }
        if (last == null) {
            throw new IllegalStateException("重试执行器异常终止");
        }
        throw last.toTerminalException();
    }

    private static double clamp01(double value) {
        if (Double.isNaN(value)) {
            return 0.5d;
        }
        return Math.max(0d, Math.min(1d, value));
    }
}
