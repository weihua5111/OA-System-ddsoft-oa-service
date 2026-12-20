package org.flowengine.admin.capacity;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;

/**
 * L1 全局准入 + AIMD 自适应并发控制。
 *
 * <p><b>准入</b>：{@link #tryAcquire()} 以 CAS 占用一个在途名额，超过当前 {@code limit} 即拒绝；
 * 请求结束由 {@link #release(long, boolean)} 归还名额并记录耗时/错误样本。</p>
 *
 * <p><b>调节</b>（独立单线程守护调度器，每秒一次，不占用 Spring 全局 @Scheduled 单线程）：</p>
 * <ol>
 *   <li>刷新本节点在线人数并按阶梯取上限 {@code cap}，当前值超过 {@code cap} 立即夹到 {@code cap}；</li>
 *   <li>滚动统计最近 {@code windowSeconds} 秒的样本：样本数达到 {@code minSamples} 时，
 *       平均耗时 &gt; 目标 或 错误率 &gt; 上限 → 乘性减 {@code max(minLimit, floor(limit × 0.7))}（至少 -1）；
 *       平均耗时 &lt; 目标一半 且未到 {@code cap} → 加性增 {@code +max(1, ceil(limit × 2%))}；</li>
 *   <li>样本不足（低流量）→ 每秒 +1 缓慢爬升至 {@code cap}。</li>
 * </ol>
 */
@Slf4j
@Component
public class AdaptiveCapacityController {

    /** 1 秒采样桶：整桶替换而非 reset，避免并发写入与清零竞争丢样本 */
    private static final class Bucket {
        final long second;
        final LongAdder count = new LongAdder();
        final LongAdder errors = new LongAdder();
        final LongAdder totalNanos = new LongAdder();

        Bucket(long second) {
            this.second = second;
        }

        void add(long nanos, boolean error) {
            count.increment();
            totalNanos.add(nanos);
            if (error) {
                errors.increment();
            }
        }
    }

    private final CapacityProperties props;
    private final OnlinePresenceTracker presence;
    private final PerUserQuotaLimiter userQuotaLimiter;

    private final AtomicInteger limit = new AtomicInteger();
    private final AtomicInteger inFlight = new AtomicInteger();
    private final AtomicLong rejected = new AtomicLong();
    private final AtomicReference<Bucket>[] buckets;

    private volatile CapacityProperties.Tier currentTier;
    private volatile long lastTickSecond = Long.MIN_VALUE;
    private volatile int lastLoggedLimit = -1;
    private volatile int lastLoggedTierCap = -1;
    private ScheduledExecutorService scheduler;

    @SuppressWarnings("unchecked")
    public AdaptiveCapacityController(CapacityProperties props, OnlinePresenceTracker presence,
                                      PerUserQuotaLimiter userQuotaLimiter) {
        this.props = props;
        this.presence = presence;
        this.userQuotaLimiter = userQuotaLimiter;
        int n = Math.max(1, props.getWindowSeconds());
        this.buckets = (AtomicReference<Bucket>[]) new AtomicReference<?>[n];
        for (int i = 0; i < n; i++) {
            this.buckets[i] = new AtomicReference<>(new Bucket(-1));
        }
        this.limit.set(Math.max(1, props.getMaxLimit()));
        this.currentTier = resolveTier(0);
    }

    @PostConstruct
    void start() {
        if (!props.isEnabled()) {
            log.info("[capacity] 动态自适应并发容量控制已禁用（flowengine.capacity.enabled=false）");
            return;
        }
        if (scheduler != null) {
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "capacity-controller");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleWithFixedDelay(this::safeTick, 1, 1, TimeUnit.SECONDS);
        log.info("[capacity] 自适应并发控制已启用: minLimit={}, maxLimit={}, targetLatencyMs={}, decreaseFactor={}, "
                        + "increaseRatio={}, windowSeconds={}, minSamples={}, maxErrorRate={}",
                props.getMinLimit(), props.getMaxLimit(), props.getTargetLatencyMs(), props.getDecreaseFactor(),
                props.getIncreaseRatio(), props.getWindowSeconds(), props.getMinSamples(), props.getMaxErrorRate());
    }

    @PreDestroy
    void stop() {
        ScheduledExecutorService s = scheduler;
        if (s != null) {
            s.shutdownNow();
        }
    }

    private void safeTick() {
        try {
            tick(System.currentTimeMillis());
        } catch (Throwable t) {
            log.error("[capacity] 自适应并发调节 tick 异常（已跳过本次，下一周期继续）", t);
        }
    }

    /** 尝试占用一个全局在途名额 */
    public boolean tryAcquire() {
        while (true) {
            int cur = inFlight.get();
            if (cur >= limit.get()) {
                rejected.incrementAndGet();
                return false;
            }
            if (inFlight.compareAndSet(cur, cur + 1)) {
                return true;
            }
        }
    }

    /** 归还在途名额并记录本次请求样本（耗时 + 是否 5xx/异常） */
    public void release(long durationNanos, boolean error) {
        inFlight.decrementAndGet();
        record(System.currentTimeMillis(), Math.max(0L, durationNanos), error);
    }

    /**
     * 调节主流程（包级可见，供单元测试用可控时间驱动；生产由调度线程每秒调用）。
     */
    void tick(long nowMs) {
        long nowSec = Math.floorDiv(nowMs, 1000L);
        if (nowSec == lastTickSecond) {
            return; // 同一秒内重复触发（时钟回拨/调度抖动）只评估一次
        }
        lastTickSecond = nowSec;
        presence.refreshLocal();
        userQuotaLimiter.evictIdle(props.getUserCacheIdleSeconds() * 1000L);

        OnlinePresenceTracker.Snapshot global = presence.snapshot();
        CapacityProperties.Tier tier = resolveTier(global.online());
        int cap = tierCap(tier);

        long[] w = windowStats(nowMs);
        long count = w[0];
        long errors = w[1];
        long totalNanos = w[2];

        int cur = limit.get();
        int base = Math.min(cur, cap);
        int next = base;
        if (count >= props.getMinSamples()) {
            double avgMs = totalNanos / 1_000_000d / count;
            double errorRate = (double) errors / count;
            if (avgMs > props.getTargetLatencyMs() || errorRate > props.getMaxErrorRate()) {
                int shrunk = (int) Math.floor(base * props.getDecreaseFactor());
                next = Math.max(minLimit(), Math.min(base - 1, shrunk));
            } else if (avgMs < props.getTargetLatencyMs() * 0.5 && base < cap) {
                int grow = Math.max(1, (int) Math.ceil(base * props.getIncreaseRatio()));
                next = Math.min(cap, base + grow);
            }
        } else if (base < cap) {
            next = base + 1;
        }
        next = Math.max(minLimit(), Math.min(cap, next));

        if (next != cur && limit.compareAndSet(cur, next)) {
            logAdjustment(global.online(), cap, cur, next);
        }
        currentTier = tier;
    }

    /** 按在线人数匹配阶梯：取 online >= threshold 的最高档；均不满足取最低档 */
    CapacityProperties.Tier resolveTier(long online) {
        List<CapacityProperties.Tier> tiers = props.getTiers();
        if (tiers == null || tiers.isEmpty()) {
            return new CapacityProperties.Tier(0, props.getMaxLimit(), 0, 0);
        }
        CapacityProperties.Tier best = null;
        CapacityProperties.Tier lowest = null;
        for (CapacityProperties.Tier t : tiers) {
            if (t == null) {
                continue;
            }
            if (lowest == null || t.getOnlineThreshold() < lowest.getOnlineThreshold()) {
                lowest = t;
            }
            if (online >= t.getOnlineThreshold()
                    && (best == null || t.getOnlineThreshold() >= best.getOnlineThreshold())) {
                best = t;
            }
        }
        if (best != null) {
            return best;
        }
        return lowest != null ? lowest : new CapacityProperties.Tier(0, props.getMaxLimit(), 0, 0);
    }

    /** 记录一条请求样本（包级可见，供单元测试注入可控时间） */
    void record(long nowMs, long nanos, boolean error) {
        int n = buckets.length;
        long sec = Math.floorDiv(nowMs, 1000L);
        AtomicReference<Bucket> ref = buckets[(int) Math.floorMod(sec, n)];
        Bucket b = ref.get();
        if (b.second != sec) {
            synchronized (ref) {
                b = ref.get();
                if (b.second != sec) {
                    b = new Bucket(sec);
                    ref.set(b);
                }
            }
        }
        b.add(nanos, error);
    }

    /** 汇总最近 windowSeconds 秒的 [样本数, 错误数, 总耗时ns] */
    private long[] windowStats(long nowMs) {
        long sec = Math.floorDiv(nowMs, 1000L);
        long count = 0;
        long errors = 0;
        long totalNanos = 0;
        for (AtomicReference<Bucket> ref : buckets) {
            Bucket b = ref.get();
            long age = sec - b.second;
            if (age < 0 || age >= buckets.length) {
                continue;
            }
            count += b.count.sum();
            errors += b.errors.sum();
            totalNanos += b.totalNanos.sum();
        }
        return new long[]{count, errors, totalNanos};
    }

    private int minLimit() {
        return Math.max(1, Math.min(props.getMinLimit(), props.getMaxLimit()));
    }

    private int tierCap(CapacityProperties.Tier tier) {
        int max = Math.max(1, props.getMaxLimit());
        return Math.max(minLimit(), Math.min(tier.getMaxInFlight(), max));
    }

    private void logAdjustment(long online, int cap, int from, int to) {
        int last = lastLoggedLimit;
        int delta = last < 0 ? Integer.MAX_VALUE : Math.abs(to - last);
        boolean significant = last < 0 || cap != lastLoggedTierCap || delta >= Math.max(8, last / 10);
        if (significant) {
            lastLoggedLimit = to;
            lastLoggedTierCap = cap;
            log.info("[capacity] 准入并发 {} -> {}（阶梯上限 {}，在线 {}，在途 {}，拒绝累计 {}）",
                    from, to, cap, online, inFlight.get(), rejected.get());
        } else {
            log.debug("[capacity] 准入并发 {} -> {}（阶梯上限 {}，在线 {}）", from, to, cap, online);
        }
    }

    public int currentLimit() {
        return limit.get();
    }

    public int inFlight() {
        return inFlight.get();
    }

    public long rejectedTotal() {
        return rejected.get();
    }

    public int currentTierMaxInFlight() {
        return tierCap(currentTier);
    }

    /** 当前生效的在线人数阶梯（每秒随 tick 更新，单用户配额与全局准入使用同一档） */
    public CapacityProperties.Tier currentTier() {
        return currentTier;
    }

    /** 采样窗口快照，供预警与后台观测读取；不改变任何调节状态 */
    public record WindowStats(long samples, long errors, double avgLatencyMs) {

        /** 5xx 占比；无样本时为 0 */
        public double errorRate() {
            return samples == 0 ? 0d : (double) errors / samples;
        }
    }

    /** 最近 windowSeconds 秒的样本汇总（只读，不触发调节） */
    public WindowStats windowStats() {
        long[] w = windowStats(System.currentTimeMillis());
        long count = w[0];
        double avgMs = count == 0 ? 0d : w[2] / 1_000_000d / count;
        return new WindowStats(count, w[1], avgMs);
    }

    /** 当前是否已处于最高阶梯档（再涨只能靠加机器，阶梯已无档可升） */
    public boolean atTopTier() {
        List<CapacityProperties.Tier> tiers = props.getTiers();
        if (tiers == null || tiers.isEmpty()) {
            return false;
        }
        int max = Integer.MIN_VALUE;
        for (CapacityProperties.Tier t : tiers) {
            if (t != null && t.getOnlineThreshold() > max) {
                max = t.getOnlineThreshold();
            }
        }
        return currentTier != null && currentTier.getOnlineThreshold() >= max;
    }
}