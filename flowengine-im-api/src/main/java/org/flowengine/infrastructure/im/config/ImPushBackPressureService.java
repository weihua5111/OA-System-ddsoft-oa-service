package org.flowengine.infrastructure.im.config;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * FlowEngine IM 消息推送背压服务
 * 当系统负载过高时自动触发背压机制，保护系统稳定性
 * 背压策略说明：
 * - 单用户待推送消息数限制
 * - 全局待推送消息数限制
 * - 单用户每秒推送频率限制
 * - 背压触发后自动恢复机制
 * @author ChenWeihua
 * @since 2026-04-06
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ImPushBackPressureService {

    private final MeterRegistry registry;

    /** 20260908-新增：动态配置服务 */
    private final ImDynamicConfigService dynamicConfigService;

    // ==================== 背压配置常量 ====================

    /** 背压检查间隔（秒） */
    private static final int BACKPRESSURE_CHECK_INTERVAL_SECONDS = 5;

    /** 阻塞记录最长保留（毫秒） */
    private static final long BLOCK_STALE_TIMEOUT_MS = 5 * 60_000L;

    /** 单机 Map 条目软上限，超出则优先清零积压条目 */
    private static final int USER_MAP_SOFT_CAP = 50_000;

    /** 背压阈值（全局积压达到此比例时触发） */
    private static final double BACKPRESSURE_THRESHOLD = 0.8;

    // ==================== 背压状态数据 ====================

    /** 全局待推送消息总数 */
    private final AtomicLong totalPending = new AtomicLong(0);

    /** 单用户待推送消息数Map: userId -> pending count */
    private final ConcurrentHashMap<String, AtomicLong> userPendingMap = new ConcurrentHashMap<>();

    /** 单用户推送频率Map: userId -> long[]{windowStartMillis, count}（1 秒滑动窗口，G2-6） */
    private final ConcurrentHashMap<String, long[]> userPushRateMap = new ConcurrentHashMap<>();

    /** 被阻塞用户Set */
    private final ConcurrentHashMap<String, Long> blockedUsers = new ConcurrentHashMap<>();

    /** 历史峰值待推送消息数 */
    private final AtomicLong peakTotalPending = new AtomicLong(0);

    /** 背压触发次数统计 */
    private final AtomicInteger backPressureTriggerCount = new AtomicInteger(0);

    // ==================== 指标 ====================

    private Counter backPressureRejectionCounter;

    private Counter backPressureRecoveryCounter;

    private io.micrometer.core.instrument.Gauge totalPendingGauge;

    // ==================== 初始化方法 ====================

    @PostConstruct
    public void init() {
        backPressureRejectionCounter = Counter.builder("im.backpressure.rejections.total")
            .tag("module", "im")
            .description("背压拒绝次数")
            .register(registry);

        backPressureRecoveryCounter = Counter.builder("im.backpressure.recoveries.total")
            .tag("module", "im")
            .description("背压恢复次数")
            .register(registry);

        totalPendingGauge = io.micrometer.core.instrument.Gauge.builder("im.backpressure.pending.total", totalPending, AtomicLong::get)
            .tag("module", "im")
            .description("全局待推送消息总数")
            .register(registry);

        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        log.info("[IM-BackPressure] 背压服务初始化完成，单用户最大积压: {}，全局最大积压: {}",
            config.getMaxPendingPerUser(), config.getMaxTotalPending());
    }

    // ==================== 推送能力检查方法 ====================

    /**
     * 检查是否可以推送消息
     *
     * G2-5 修复：并入 per-user 积压上限检查（仅检查，不递增计数，
     * 与 {@link #canPushAndIncrement} 的用户级判定对齐），
     * 避免主路径 {@code canPush} 绕开单用户上限导致 per-user 背压失效。
     *
     * @param userId 用户ID
     * @return true=允许推送 false=禁止推送
     */
    public boolean canPush(String userId) {
        if (userId == null || userId.isBlank()) {
            return false;
        }

        // 检查用户是否被阻塞
        if (isUserBlocked(userId)) {
            log.debug("[IM-BackPressure] 用户已被阻塞，拒绝推送，userId: {}", userId);
            return false;
        }

        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();

        // G2-5：检查 per-user 积压上限
        long userPending = getUserPendingCount(userId);
        if (userPending >= config.getMaxPendingPerUser()) {
            log.warn("[IM-BackPressure] 用户积压已满，拒绝推送，userId: {}，pending: {}",
                userId, userPending);
            return false;
        }

        // 检查全局积压（使用动态配置）
        long currentTotal = totalPending.get();
        if (currentTotal >= config.getMaxTotalPending()) {
            log.warn("[IM-BackPressure] 全局积压已满，禁止推送，totalPending: {}", currentTotal);
            return false;
        }

        return true;
    }

    /**
     * 检查是否可以推送并增加计数
     *
     * @param userId 用户ID
     * @param count 要推送的消息数量
     * @return true=允许推送 false=禁止推送
     */
    public boolean canPushAndIncrement(String userId, int count) {
        // 使用动态配置
        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();

        // 检查用户积压
        long userPending = userPendingMap.computeIfAbsent(userId, k -> new AtomicLong(0)).get();
        if (userPending >= config.getMaxPendingPerUser()) {
            log.warn("[IM-BackPressure] 用户积压过多，阻塞用户，userId: {}，pending: {}", userId, userPending);
            blockUser(userId, "用户积压过多");
            backPressureRejectionCounter.increment();
            backPressureTriggerCount.incrementAndGet();
            return false;
        }

        // 检查全局积压
        long currentTotal = totalPending.get();
        long threshold = (long) (config.getMaxTotalPending() * BACKPRESSURE_THRESHOLD);

        if (currentTotal >= config.getMaxTotalPending()) {
            log.warn("[IM-BackPressure] 全局积压已满，触发背压，totalPending: {}", currentTotal);
            blockUser(userId, "全局积压已满");
            backPressureRejectionCounter.increment();
            backPressureTriggerCount.incrementAndGet();
            return false;
        }

        // 接近阈值时记录警告
        if (currentTotal >= threshold) {
            log.warn("[IM-BackPressure] 全局积压接近阈值，totalPending: {}/{} ({}%)",
                currentTotal, config.getMaxTotalPending(), (currentTotal * 100) / config.getMaxTotalPending());
        }

        // 增加积压计数
        incrementPending(userId, count);

        return true;
    }

    /**
     * 检查推送频率是否超限（G2-6：改为 1 秒时间窗口，窗口自愈，不再依赖定时全量重置）
     *
     * @param userId 用户ID
     * @return true=允许 false=频率超限
     */
    public boolean checkPushRate(String userId) {
        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        long now = System.currentTimeMillis();
        long windowStartMs = now - (now % 1000L); // 1 秒窗口起点
        long[] bucket = userPushRateMap.computeIfAbsent(userId, k -> new long[]{windowStartMs, 0L});

        // 按桶对象串行化，保证"窗口判断 + 计数"原子
        synchronized (bucket) {
            if (bucket[0] != windowStartMs) {
                // 窗口过期自愈重置
                bucket[0] = windowStartMs;
                bucket[1] = 0L;
            }
            if (bucket[1] >= config.getMaxPushesPerUserPerSecond()) {
                log.debug("[IM-BackPressure] 用户推送频率超限，userId: {}，rate: {}", userId, bucket[1]);
                return false;
            }
            bucket[1]++;
        }
        return true;
    }

    // ==================== 积压消息数管理 ====================

    /**
     * 增加积压消息数
     */
    public void incrementPending(String userId, int count) {
        totalPending.addAndGet(count);
        userPendingMap.computeIfAbsent(userId, k -> new AtomicLong(0)).addAndGet(count);

        // 更新峰值
        long currentTotal = totalPending.get();
        peakTotalPending.updateAndGet(peak -> Math.max(peak, currentTotal));
    }

    /**
     * 减少积压消息数
     */
    public void decrementPending(String userId, int count) {
        totalPending.updateAndGet(v -> Math.max(0, v - count));
        AtomicLong userPending = userPendingMap.get(userId);
        if (userPending != null) {
            userPending.updateAndGet(v -> Math.max(0, v - count));
        }
    }

    /**
     * 推送完成后处理
     */
    public void onPushComplete(String userId, int count) {
        decrementPending(userId, count);

        // 检查是否需要解除阻塞（使用动态配置）
        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        if (isUserBlocked(userId)) {
            long userPending = getUserPendingCount(userId);
            if (userPending < config.getMaxPendingPerUser() / 2) {
                unblockUser(userId);
                backPressureRecoveryCounter.increment();
                log.info("[IM-BackPressure] 用户背压恢复，userId: {}，pending: {}", userId, userPending);
            }
        }
    }

    // ==================== 用户阻塞管理 ====================

    /**
     * 阻塞用户
     */
    private void blockUser(String userId, String reason) {
        blockedUsers.put(userId, System.currentTimeMillis());
        log.warn("[IM-BackPressure] 用户被阻塞，原因: userId: {}，reason: {}", userId, reason);
    }

    /**
     * 解除用户阻塞
     */
    private void unblockUser(String userId) {
        blockedUsers.remove(userId);
    }

    /**
     * 检查用户是否被阻塞
     */
    public boolean isUserBlocked(String userId) {
        return blockedUsers.containsKey(userId);
    }

    /**
     * 获取被阻塞用户数
     */
    public int getBlockedUserCount() {
        return blockedUsers.size();
    }

    /**
     * 获取被阻塞用户列表
     */
    public java.util.Set<String> getBlockedUsers() {
        return new java.util.HashSet<>(blockedUsers.keySet());
    }

    // ==================== 清理和维护方法 ====================

    /**
     * 清理超时的阻塞记录
     */
    public void cleanupStaleBlocks(long timeoutMs) {
        long now = System.currentTimeMillis();
        blockedUsers.entrySet().removeIf(entry -> {
            if (now - entry.getValue() > timeoutMs) {
                log.info("[IM-BackPressure] 清理超时阻塞记录，userId: {}", entry.getKey());
                return true;
            }
            return false;
        });
    }

    /**
     * 清理积压为 0 的用户条目，防止 Map 无界增长。
     */
    public void pruneIdleUserMaps() {
        userPendingMap.entrySet().removeIf(e -> e.getValue() == null || e.getValue().get() <= 0);
        if (userPendingMap.size() > USER_MAP_SOFT_CAP) {
            // 极端情况：按值升序丢掉最低积压条目，直到回到软上限
            userPendingMap.entrySet().stream()
                    .sorted((a, b) -> Long.compare(a.getValue().get(), b.getValue().get()))
                    .limit(Math.max(0, userPendingMap.size() - USER_MAP_SOFT_CAP))
                    .map(java.util.Map.Entry::getKey)
                    .toList()
                    .forEach(userPendingMap::remove);
            log.warn("[IM-BackPressure] userPendingMap 超软上限，已裁剪至 {}", userPendingMap.size());
        }
        if (userPushRateMap.size() > USER_MAP_SOFT_CAP) {
            userPushRateMap.clear();
        }
    }

    /**
     * 定时维护：清超时阻塞、裁剪空闲 Map。
     * G2-6：频率桶改为 1 秒时间窗口自愈后，不再全量重置（resetPushRates），
     * 否则每 5 秒清空会放大实际限速窗口、削弱频率限制。
     */
    @Scheduled(fixedDelay = BACKPRESSURE_CHECK_INTERVAL_SECONDS * 1000L)
    public void scheduledMaintain() {
        try {
            cleanupStaleBlocks(BLOCK_STALE_TIMEOUT_MS);
            pruneIdleUserMaps();
            globalRecovery();
        } catch (Exception e) {
            log.debug("[IM-BackPressure] 定时维护失败: {}", e.getMessage());
        }
    }

    /**
     * 重置推送频率计数（保留兼容入口：仅作防御性清理，由窗口自愈承担主职责）
     */
    public void resetPushRates() {
        userPushRateMap.replaceAll((k, v) -> new long[]{System.currentTimeMillis() - (System.currentTimeMillis() % 1000L), 0L});
    }

    /**
     * 全局恢复
     */
    public void globalRecovery() {
        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        long currentTotal = totalPending.get();
        if (currentTotal < config.getMaxTotalPending() * BACKPRESSURE_THRESHOLD) {
            blockedUsers.clear();
            log.info("[IM-BackPressure] 全局背压恢复，totalPending: {}", currentTotal);
        }
    }

    // ==================== 指标获取方法 ====================

    /**
     * 获取全局待推送消息数
     */
    public long getTotalPending() {
        return totalPending.get();
    }

    /**
     * 获取历史峰值消息数
     */
    public long getPeakPending() {
        return peakTotalPending.get();
    }

    /**
     * 获取用户待推送消息数
     */
    public long getUserPendingCount(String userId) {
        AtomicLong userPending = userPendingMap.get(userId);
        return userPending != null ? userPending.get() : 0;
    }

    /**
     * 获取背压触发次数
     */
    public int getBackPressureTriggerCount() {
        return backPressureTriggerCount.get();
    }

    /**
     * 获取积压使用百分比
     */
    public double getBacklogUsagePercent() {
        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        return (totalPending.get() * 100.0) / config.getMaxTotalPending();
    }

    /**
     * 获取背压统计
     */
    public BackPressureStats getStats() {
        ImDynamicConfigService.DynamicConfig config = dynamicConfigService.getCurrentConfig();
        return new BackPressureStats(
            totalPending.get(),
            peakTotalPending.get(),
            config.getMaxTotalPending(),
            blockedUsers.size(),
            backPressureTriggerCount.get(),
            getBacklogUsagePercent(),
            userPendingMap.size()
        );
    }

    /**
     * 背压统计数据
     */
    public record BackPressureStats(
        long currentPending,
        long peakPending,
        int maxPending,
        int blockedUsers,
        int triggerCount,
        double usagePercent,
        int activeUserCount
    ) {
    }

    @PreDestroy
    public void destroy() {
        log.info("[IM-BackPressure] 背压服务已关闭，被阻塞用户数: {}", blockedUsers.size());
    }

    /**
     * 20260908-新增：响应动态配置变更
     */
    public void onDynamicConfigChanged() {
        ImDynamicConfigService.DynamicConfig newConfig = dynamicConfigService.getCurrentConfig();
        log.info("[IM-BackPressure] 响应动态配置变更: 新配置={}", newConfig);

        // 检查当前积压是否超过新配置限制
        long currentTotal = totalPending.get();
        if (currentTotal > newConfig.getMaxTotalPending()) {
            log.warn("[IM-BackPressure] 当前积压({})超过新配置上限({})，可能需要清理积压",
                    currentTotal, newConfig.getMaxTotalPending());
        }
    }
}
