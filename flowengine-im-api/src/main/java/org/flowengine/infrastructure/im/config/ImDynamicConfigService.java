package org.flowengine.infrastructure.im.config;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 20260908-新增：IM动态配置服务
 * <p>
 * 20260911-修正：按在线规模切换的参数分两类——
 * <ul>
 *   <li><b>已生效</b>：SSE/WS 连接上限、推送限流 Semaphore、背压阈值（由 RealtimePush / Sse / Registry 读取）；</li>
 *   <li><b>仅建议值（advisory）</b>：{@code dbMaxPoolSize}、{@code redisLettuceMax*}、{@code redissonPoolSize}、
 *       线程池 core/max —— <b>不会</b>回写 Hikari/Lettuce/Executor Bean，避免运维误判已弹性扩容。</li>
 * </ul>
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Service
public class ImDynamicConfigService {

    /**
     * 用户规模枚举（精细化阶梯）
     */
    public enum UserScale {
        TINY("微小规模", 0, 100),
        SMALL("小规模", 100, 500),
        MEDIUM_SMALL("中小规模", 500, 1000),
        MEDIUM("中规模", 1000, 2500),
        MEDIUM_LARGE("中大规模", 2500, 5000),
        LARGE("大规模", 5000, 7500),
        EXTRA_LARGE("超大规模", 7500, 10000),
        HUGE("极大规模", 10000, 20000),
        MASSIVE("海量规模", 20000, Integer.MAX_VALUE);

        private final String name;
        public final int minUsers;
        public final int maxUsers;

        UserScale(String name, int minUsers, int maxUsers) {
            this.name = name;
            this.minUsers = minUsers;
            this.maxUsers = maxUsers;
        }

        public static UserScale getScale(int onlineUsers) {
            for (UserScale scale : values()) {
                if (onlineUsers >= scale.minUsers && onlineUsers < scale.maxUsers) {
                    return scale;
                }
            }
            return MASSIVE;
        }
    }

    /**
     * 动态配置类
     */
    @Getter
    public static class DynamicConfig {
        // SSE配置
        private int maxSseConnections;
        private int maxSseConnectionsPerUser;
        private int sseAsyncSendThreads;

        // WebSocket配置
        private int maxWebSocketConnections;
        private int webSocketSendThreadsPerUser;

        // —— 以下为 advisory（建议值），不回写外部连接池 ——
        /** 建议值，未应用到 Hikari */
        @Deprecated
        private int dbMaxPoolSize;
        /** 建议值，未应用到 Hikari */
        @Deprecated
        private int dbMinIdle;

        /** 建议值，未应用到 Lettuce */
        @Deprecated
        private int redisLettuceMaxActive;
        /** 建议值，未应用到 Lettuce */
        @Deprecated
        private int redisLettuceMaxIdle;
        /** 建议值，未应用到 Redisson */
        @Deprecated
        private int redissonPoolSize;

        // 线程池建议值（imBroadcastExecutor 等为启动期固定，不随档位热更新）
        private int messageExecutorCoreThreads;
        private int messageExecutorMaxThreads;
        private int messageExecutorQueueSize;

        private int broadcastExecutorCoreThreads;
        private int broadcastExecutorMaxThreads;
        private int broadcastExecutorQueueSize;

        // 背压配置
        private int maxTotalPending;
        private int maxPendingPerUser;
        private int maxPushesPerUserPerSecond;

        // 限流配置
        private int sendRateLimiterPermits;
        private long rateLimitTimeoutMs;

        public DynamicConfig() {
            // 默认微小规模配置
            applyTinyScale();
        }

        public void applyTinyScale() {
            this.maxSseConnections = 1000;
            this.maxSseConnectionsPerUser = 3;
            this.sseAsyncSendThreads = 2;

            this.maxWebSocketConnections = 1000;
            this.webSocketSendThreadsPerUser = 1;

            this.dbMaxPoolSize = 20;
            this.dbMinIdle = 5;

            this.redisLettuceMaxActive = 5;
            this.redisLettuceMaxIdle = 3;
            this.redissonPoolSize = 16;

            this.messageExecutorCoreThreads = 10;
            this.messageExecutorMaxThreads = 40;
            this.messageExecutorQueueSize = 500;

            this.broadcastExecutorCoreThreads = 5;
            this.broadcastExecutorMaxThreads = 20;
            this.broadcastExecutorQueueSize = 200;

            this.maxTotalPending = 1000;
            this.maxPendingPerUser = 20;
            this.maxPushesPerUserPerSecond = 5;

            this.sendRateLimiterPermits = 100;
            this.rateLimitTimeoutMs = 200;
        }

        public void applySmallScale() {
            this.maxSseConnections = 5000;
            this.maxSseConnectionsPerUser = 5;
            this.sseAsyncSendThreads = 5;

            this.maxWebSocketConnections = 5000;
            this.webSocketSendThreadsPerUser = 1;

            this.dbMaxPoolSize = 50;
            this.dbMinIdle = 10;

            this.redisLettuceMaxActive = 10;
            this.redisLettuceMaxIdle = 5;
            this.redissonPoolSize = 32;

            this.messageExecutorCoreThreads = 25;
            this.messageExecutorMaxThreads = 100;
            this.messageExecutorQueueSize = 1000;

            this.broadcastExecutorCoreThreads = 15;
            this.broadcastExecutorMaxThreads = 50;
            this.broadcastExecutorQueueSize = 500;

            this.maxTotalPending = 5000;
            this.maxPendingPerUser = 50;
            this.maxPushesPerUserPerSecond = 8;

            this.sendRateLimiterPermits = 500;
            this.rateLimitTimeoutMs = 150;
        }

        public void applyMediumSmallScale() {
            this.maxSseConnections = 10000;
            this.maxSseConnectionsPerUser = 5;
            this.sseAsyncSendThreads = 10;

            this.maxWebSocketConnections = 10000;
            this.webSocketSendThreadsPerUser = 1;

            this.dbMaxPoolSize = 100;
            this.dbMinIdle = 20;

            this.redisLettuceMaxActive = 20;
            this.redisLettuceMaxIdle = 10;
            this.redissonPoolSize = 64;

            this.messageExecutorCoreThreads = 50;
            this.messageExecutorMaxThreads = 200;
            this.messageExecutorQueueSize = 2000;

            this.broadcastExecutorCoreThreads = 30;
            this.broadcastExecutorMaxThreads = 100;
            this.broadcastExecutorQueueSize = 1000;

            this.maxTotalPending = 10000;
            this.maxPendingPerUser = 100;
            this.maxPushesPerUserPerSecond = 10;

            this.sendRateLimiterPermits = 1000;
            this.rateLimitTimeoutMs = 100;
        }

        public void applyMediumScale() {
            this.maxSseConnections = 20000;
            this.maxSseConnectionsPerUser = 5;
            this.sseAsyncSendThreads = 20;

            this.maxWebSocketConnections = 20000;
            this.webSocketSendThreadsPerUser = 1;

            this.dbMaxPoolSize = 150;
            this.dbMinIdle = 30;

            this.redisLettuceMaxActive = 35;
            this.redisLettuceMaxIdle = 18;
            this.redissonPoolSize = 80;

            this.messageExecutorCoreThreads = 75;
            this.messageExecutorMaxThreads = 300;
            this.messageExecutorQueueSize = 3000;

            this.broadcastExecutorCoreThreads = 40;
            this.broadcastExecutorMaxThreads = 150;
            this.broadcastExecutorQueueSize = 1500;

            this.maxTotalPending = 20000;
            this.maxPendingPerUser = 150;
            this.maxPushesPerUserPerSecond = 15;

            this.sendRateLimiterPermits = 2000;
            this.rateLimitTimeoutMs = 80;
        }

        public void applyMediumLargeScale() {
            this.maxSseConnections = 35000;
            this.maxSseConnectionsPerUser = 5;
            this.sseAsyncSendThreads = 35;

            this.maxWebSocketConnections = 35000;
            this.webSocketSendThreadsPerUser = 1;

            this.dbMaxPoolSize = 250;
            this.dbMinIdle = 50;

            this.redisLettuceMaxActive = 50;
            this.redisLettuceMaxIdle = 25;
            this.redissonPoolSize = 120;

            this.messageExecutorCoreThreads = 125;
            this.messageExecutorMaxThreads = 500;
            this.messageExecutorQueueSize = 5000;

            this.broadcastExecutorCoreThreads = 60;
            this.broadcastExecutorMaxThreads = 250;
            this.broadcastExecutorQueueSize = 2500;

            this.maxTotalPending = 35000;
            this.maxPendingPerUser = 250;
            this.maxPushesPerUserPerSecond = 20;

            this.sendRateLimiterPermits = 3500;
            this.rateLimitTimeoutMs = 60;
        }

        public void applyLargeScale() {
            this.maxSseConnections = 50000;
            this.maxSseConnectionsPerUser = 10;
            this.sseAsyncSendThreads = 50;

            this.maxWebSocketConnections = 50000;
            this.webSocketSendThreadsPerUser = 1;

            this.dbMaxPoolSize = 350;
            this.dbMinIdle = 70;

            this.redisLettuceMaxActive = 80;
            this.redisLettuceMaxIdle = 40;
            this.redissonPoolSize = 200;

            this.messageExecutorCoreThreads = 175;
            this.messageExecutorMaxThreads = 700;
            this.messageExecutorQueueSize = 7000;

            this.broadcastExecutorCoreThreads = 80;
            this.broadcastExecutorMaxThreads = 350;
            this.broadcastExecutorQueueSize = 3500;

            this.maxTotalPending = 50000;
            this.maxPendingPerUser = 400;
            this.maxPushesPerUserPerSecond = 25;

            this.sendRateLimiterPermits = 5000;
            this.rateLimitTimeoutMs = 50;
        }

        public void applyExtraLargeScale() {
            this.maxSseConnections = 75000;
            this.maxSseConnectionsPerUser = 10;
            this.sseAsyncSendThreads = 75;

            this.maxWebSocketConnections = 75000;
            this.webSocketSendThreadsPerUser = 1;

            this.dbMaxPoolSize = 450;
            this.dbMinIdle = 90;

            this.redisLettuceMaxActive = 120;
            this.redisLettuceMaxIdle = 60;
            this.redissonPoolSize = 300;

            this.messageExecutorCoreThreads = 225;
            this.messageExecutorMaxThreads = 900;
            this.messageExecutorQueueSize = 9000;

            this.broadcastExecutorCoreThreads = 100;
            this.broadcastExecutorMaxThreads = 450;
            this.broadcastExecutorQueueSize = 4500;

            this.maxTotalPending = 75000;
            this.maxPendingPerUser = 600;
            this.maxPushesPerUserPerSecond = 35;

            this.sendRateLimiterPermits = 7500;
            this.rateLimitTimeoutMs = 40;
        }

        public void applyHugeScale() {
            this.maxSseConnections = 100000;
            this.maxSseConnectionsPerUser = 10;
            this.sseAsyncSendThreads = 100;

            this.maxWebSocketConnections = 100000;
            this.webSocketSendThreadsPerUser = 1;

            this.dbMaxPoolSize = 600;
            this.dbMinIdle = 120;

            this.redisLettuceMaxActive = 200;
            this.redisLettuceMaxIdle = 100;
            this.redissonPoolSize = 400;

            this.messageExecutorCoreThreads = 300;
            this.messageExecutorMaxThreads = 1200;
            this.messageExecutorQueueSize = 12000;

            this.broadcastExecutorCoreThreads = 150;
            this.broadcastExecutorMaxThreads = 600;
            this.broadcastExecutorQueueSize = 6000;

            this.maxTotalPending = 100000;
            this.maxPendingPerUser = 800;
            this.maxPushesPerUserPerSecond = 45;

            this.sendRateLimiterPermits = 10000;
            this.rateLimitTimeoutMs = 30;
        }

        public void applyMassiveScale() {
            this.maxSseConnections = 200000;
            this.maxSseConnectionsPerUser = 10;
            this.sseAsyncSendThreads = 200;

            this.maxWebSocketConnections = 200000;
            this.webSocketSendThreadsPerUser = 1;

            this.dbMaxPoolSize = 1000;
            this.dbMinIdle = 200;

            this.redisLettuceMaxActive = 400;
            this.redisLettuceMaxIdle = 200;
            this.redissonPoolSize = 800;

            this.messageExecutorCoreThreads = 500;
            this.messageExecutorMaxThreads = 2000;
            this.messageExecutorQueueSize = 20000;

            this.broadcastExecutorCoreThreads = 250;
            this.broadcastExecutorMaxThreads = 1000;
            this.broadcastExecutorQueueSize = 10000;

            this.maxTotalPending = 200000;
            this.maxPendingPerUser = 1000;
            this.maxPushesPerUserPerSecond = 60;

            this.sendRateLimiterPermits = 20000;
            this.rateLimitTimeoutMs = 20;
        }

        @Override
        public String toString() {
            return "DynamicConfig{" +
                    "maxSseConnections=" + maxSseConnections +
                    ", maxSseConnectionsPerUser=" + maxSseConnectionsPerUser +
                    ", sseAsyncSendThreads=" + sseAsyncSendThreads +
                    ", maxWebSocketConnections=" + maxWebSocketConnections +
                    ", dbMaxPoolSize=" + dbMaxPoolSize +
                    ", dbMinIdle=" + dbMinIdle +
                    ", redisLettuceMaxActive=" + redisLettuceMaxActive +
                    ", redisLettuceMaxIdle=" + redisLettuceMaxIdle +
                    ", redissonPoolSize=" + redissonPoolSize +
                    ", messageExecutorCoreThreads=" + messageExecutorCoreThreads +
                    ", messageExecutorMaxThreads=" + messageExecutorMaxThreads +
                    ", maxTotalPending=" + maxTotalPending +
                    ", maxPendingPerUser=" + maxPendingPerUser +
                    ", sendRateLimiterPermits=" + sendRateLimiterPermits +
                    '}';
        }
    }

    // 当前配置
    private volatile DynamicConfig currentConfig = new DynamicConfig();

    // 当前用户规模
    private volatile UserScale currentScale = UserScale.SMALL;

    // 当前在线用户数
    private final AtomicInteger currentOnlineUsers = new AtomicInteger(0);

    // 配置变更次数统计
    private final AtomicLong configChangeCount = new AtomicLong(0);

    // 配置变更历史（最近10次）
    private final Map<Long, ConfigChangeRecord> changeHistory = new ConcurrentHashMap<>();

    /**
     * 配置变更记录
     */
    @Getter
    public static class ConfigChangeRecord {
        private final long timestamp;
        private final int onlineUsers;
        private final UserScale oldScale;
        private final UserScale newScale;
        private final String reason;

        public ConfigChangeRecord(int onlineUsers, UserScale oldScale, UserScale newScale, String reason) {
            this.timestamp = System.currentTimeMillis();
            this.onlineUsers = onlineUsers;
            this.oldScale = oldScale;
            this.newScale = newScale;
            this.reason = reason;
        }
    }

    /**
     * 更新在线用户数并自动调整配置
     *
     * @param onlineUsers 当前在线用户数
     * @param reason      调整原因
     * @return 是否发生了配置变更
     */
    public synchronized boolean updateOnlineUsers(int onlineUsers, String reason) {
        currentOnlineUsers.set(onlineUsers);
        UserScale newScale = UserScale.getScale(onlineUsers);

        if (newScale != currentScale) {
            UserScale oldScale = currentScale;
            currentScale = newScale;

            // 应用新配置
            applyScaleConfig(newScale);

            // 记录变更历史
            long changeId = configChangeCount.incrementAndGet();
            ConfigChangeRecord record = new ConfigChangeRecord(onlineUsers, oldScale, newScale, reason);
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
    private void applyScaleConfig(UserScale scale) {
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
    public synchronized void manualSetScale(UserScale scale, String reason) {
        if (scale != currentScale) {
            UserScale oldScale = currentScale;
            currentScale = scale;

            applyScaleConfig(scale);

            long changeId = configChangeCount.incrementAndGet();
            ConfigChangeRecord record = new ConfigChangeRecord(
                    currentOnlineUsers.get(), oldScale, scale, reason);
            changeHistory.put(changeId, record);

            log.info("[DynamicConfig] 配置已手动调整: {} -> {}, 原因: {}, 变更次数: {}",
                    oldScale.name, scale.name, reason, changeId);
        }
    }

    /**
     * 获取当前配置
     */
    public DynamicConfig getCurrentConfig() {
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
    public UserScale getCurrentScale() {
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
    public Map<Long, ConfigChangeRecord> getChangeHistory() {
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
        for (UserScale scale : UserScale.values()) {
            DynamicConfig tempConfig = new DynamicConfig();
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
        currentScale = UserScale.TINY;
        currentOnlineUsers.set(0);
        configChangeCount.set(0);
        changeHistory.clear();

        log.info("[DynamicConfig] 配置已重置为默认值");
    }
}
