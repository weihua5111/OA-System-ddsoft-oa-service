package org.flowengine.infrastructure.im.config;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.value.ImConfigChangeRecord;
import org.flowengine.im.domain.model.value.ImDynamicConfig;
import org.flowengine.im.domain.model.value.ImUserScale;
import org.flowengine.im.domain.repository.ImDynamicConfigPort;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * IM动态配置服务
 * <p>
 * 按在线规模切换的参数分两类——
 * <ul>
 *   <li><b>已生效</b>：SSE/WS 连接上限、推送限流 Semaphore、背压阈值（由 RealtimePush / Sse / Registry 读取）；</li>
 *   <li><b>仅建议值（advisory）</b>：{@code dbMaxPoolSize}、{@code redisLettuceMax*}、{@code redissonPoolSize}、
 *       线程池 core/max —— <b>不会</b>回写 Hikari/Lettuce/Executor Bean，避免运维误判已弹性扩容。</li>
 * </ul>
 *
 */
@Slf4j
@Service
public class ImDynamicConfigService implements ImDynamicConfigPort {

    // 当前配置
    private volatile ImDynamicConfig currentConfig = new ImDynamicConfig();

    // 当前用户规模
    private volatile ImUserScale currentScale = ImUserScale.SMALL;

    // 当前在线用户数
    private final AtomicInteger currentOnlineUsers = new AtomicInteger(0);

    // 配置变更次数统计
    private final AtomicLong configChangeCount = new AtomicLong(0);

    // 配置变更历史（最近10次）
    private final Map<Long, ImConfigChangeRecord> changeHistory = new ConcurrentHashMap<>();

    /**
     * 更新在线用户数并自动调整配置
     *
     * @param onlineUsers 当前在线用户数
     * @param reason      调整原因
     * @return 是否发生了配置变更
     */
    public synchronized boolean updateOnlineUsers(int onlineUsers, String reason) {
        currentOnlineUsers.set(onlineUsers);
        ImUserScale newScale = ImUserScale.getScale(onlineUsers);

        if (newScale != currentScale) {
            ImUserScale oldScale = currentScale;
            currentScale = newScale;

            // 应用新配置
            applyScaleConfig(newScale);

            // 记录变更历史
            long changeId = configChangeCount.incrementAndGet();
            ImConfigChangeRecord record = new ImConfigChangeRecord(onlineUsers, oldScale, newScale, reason);
            changeHistory.put(changeId, record);

            // 保留最近10条记录
            if (changeHistory.size() > 10) {
                changeHistory.entrySet().stream()
                        .min(Map.Entry.comparingByKey())
                        .ifPresent(entry -> changeHistory.remove(entry.getKey()));
            }

            log.info("[DynamicConfig] 配置已自动调整: 在线用户数={}, {} -> {}, 原因: {}, 变更次数: {}",
                    onlineUsers, oldScale.name, newScale.name, reason, changeId);
            log.info("[DynamicConfig] 新配置: {}", currentConfig);

            return true;
        }

        return false;
    }

    /**
     * 应用指定规模的配置
     */
    private void applyScaleConfig(ImUserScale scale) {
        switch (scale) {
            case TINY:
                currentConfig.applyTinyScale();
                break;
            case SMALL:
                currentConfig.applySmallScale();
                break;
            case MEDIUM_SMALL:
                currentConfig.applyMediumSmallScale();
                break;
            case MEDIUM:
                currentConfig.applyMediumScale();
                break;
            case MEDIUM_LARGE:
                currentConfig.applyMediumLargeScale();
                break;
            case LARGE:
                currentConfig.applyLargeScale();
                break;
            case EXTRA_LARGE:
                currentConfig.applyExtraLargeScale();
                break;
            case HUGE:
                currentConfig.applyHugeScale();
                break;
            case MASSIVE:
                currentConfig.applyMassiveScale();
                break;
        }
    }

    /**
     * 手动设置配置规模
     *
     * @param scale  目标规模
     * @param reason 设置原因
     */
    public synchronized void manualSetScale(ImUserScale scale, String reason) {
        if (scale != currentScale) {
            ImUserScale oldScale = currentScale;
            currentScale = scale;

            applyScaleConfig(scale);

            long changeId = configChangeCount.incrementAndGet();
            ImConfigChangeRecord record = new ImConfigChangeRecord(
                    currentOnlineUsers.get(), oldScale, scale, reason);
            changeHistory.put(changeId, record);

            log.info("[DynamicConfig] 配置已手动调整: {} -> {}, 原因: {}, 变更次数: {}",
                    oldScale.name, scale.name, reason, changeId);
        }
    }

    /**
     * 获取当前配置
     */
    public ImDynamicConfig getCurrentConfig() {
        return currentConfig;
    }

    /**
     * 获取当前在线用户数
     */
    public int getCurrentOnlineUsers() {
        return currentOnlineUsers.get();
    }

    /**
     * 获取当前用户规模
     */
    public ImUserScale getCurrentScale() {
        return currentScale;
    }

    /**
     * 获取配置变更次数
     */
    public long getConfigChangeCount() {
        return configChangeCount.get();
    }

    /**
     * 获取配置变更历史
     */
    public Map<Long, ImConfigChangeRecord> getChangeHistory() {
        return new ConcurrentHashMap<>(changeHistory);
    }

    /**
     * 获取配置统计信息（区分已生效字段与 advisory）
     */
    public Map<String, Object> getStats() {
        Map<String, Object> applied = new java.util.LinkedHashMap<>();
        applied.put("maxSseConnections", currentConfig.maxSseConnections);
        applied.put("maxSseConnectionsPerUser", currentConfig.maxSseConnectionsPerUser);
        applied.put("maxWebSocketConnections", currentConfig.maxWebSocketConnections);
        applied.put("maxTotalPending", currentConfig.maxTotalPending);
        applied.put("maxPendingPerUser", currentConfig.maxPendingPerUser);
        applied.put("maxPushesPerUserPerSecond", currentConfig.maxPushesPerUserPerSecond);
        applied.put("sendRateLimiterPermits", currentConfig.sendRateLimiterPermits);
        applied.put("rateLimitTimeoutMs", currentConfig.rateLimitTimeoutMs);

        Map<String, Object> advisory = new java.util.LinkedHashMap<>();
        advisory.put("dbMaxPoolSize", currentConfig.dbMaxPoolSize);
        advisory.put("dbMinIdle", currentConfig.dbMinIdle);
        advisory.put("redisLettuceMaxActive", currentConfig.redisLettuceMaxActive);
        advisory.put("redisLettuceMaxIdle", currentConfig.redisLettuceMaxIdle);
        advisory.put("redissonPoolSize", currentConfig.redissonPoolSize);
        advisory.put("messageExecutorMaxThreads", currentConfig.messageExecutorMaxThreads);
        advisory.put("broadcastExecutorMaxThreads", currentConfig.broadcastExecutorMaxThreads);
        advisory.put("note", "advisory 字段不会回写 Hikari/Lettuce/线程池 Bean");

        return Map.of(
                "currentScale", currentScale.name(),
                "currentOnlineUsers", currentOnlineUsers.get(),
                "configChangeCount", configChangeCount.get(),
                "applied", applied,
                "advisory", advisory,
                "changeHistorySize", changeHistory.size()
        );
    }

    /**
     * 获取所有配置阶梯对比表
     */
    public Map<String, Object> getTierComparison() {
        Map<String, Object> comparison = new java.util.LinkedHashMap<>();

        // 为每个规模创建临时配置对象
        for (ImUserScale scale : ImUserScale.values()) {
            ImDynamicConfig tempConfig = new ImDynamicConfig();
            Map<String, Object> tierConfig = new java.util.LinkedHashMap<>();

            switch (scale) {
                case TINY:
                    tempConfig.applyTinyScale();
                    break;
                case SMALL:
                    tempConfig.applySmallScale();
                    break;
                case MEDIUM_SMALL:
                    tempConfig.applyMediumSmallScale();
                    break;
                case MEDIUM:
                    tempConfig.applyMediumScale();
                    break;
                case MEDIUM_LARGE:
                    tempConfig.applyMediumLargeScale();
                    break;
                case LARGE:
                    tempConfig.applyLargeScale();
                    break;
                case EXTRA_LARGE:
                    tempConfig.applyExtraLargeScale();
                    break;
                case HUGE:
                    tempConfig.applyHugeScale();
                    break;
                case MASSIVE:
                    tempConfig.applyMassiveScale();
                    break;
            }

            tierConfig.put("userRange", scale.minUsers + "-" + scale.maxUsers);
            // 已生效
            tierConfig.put("maxSseConnections", tempConfig.maxSseConnections);
            tierConfig.put("maxWebSocketConnections", tempConfig.maxWebSocketConnections);
            tierConfig.put("maxTotalPending", tempConfig.maxTotalPending);
            tierConfig.put("sendRateLimiterPermits", tempConfig.sendRateLimiterPermits);
            // advisory（未回写外部池）
            Map<String, Object> advisory = new java.util.LinkedHashMap<>();
            advisory.put("dbMaxPoolSize", tempConfig.dbMaxPoolSize);
            advisory.put("redisLettuceMaxActive", tempConfig.redisLettuceMaxActive);
            advisory.put("redissonPoolSize", tempConfig.redissonPoolSize);
            tierConfig.put("advisory", advisory);

            comparison.put(scale.name(), tierConfig);
        }

        comparison.put("_meta", Map.of(
                "appliedFields", java.util.List.of(
                        "maxSseConnections", "maxWebSocketConnections", "maxTotalPending", "sendRateLimiterPermits"),
                "advisoryNote", "db/redis/thread pool 档位值为建议值，不会热更新外部连接池"
        ));

        return comparison;
    }

    /**
     * 重置为默认配置
     */
    public synchronized void resetToDefault() {
        currentConfig.applyTinyScale();
        currentScale = ImUserScale.TINY;
        currentOnlineUsers.set(0);
        configChangeCount.set(0);
        changeHistory.clear();

        log.info("[DynamicConfig] 配置已重置为默认值");
    }
}
