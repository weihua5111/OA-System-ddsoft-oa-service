package org.flowengine.im.domain.model.value;

import lombok.Getter;

/**
 * IM 动态配置（20261212 R6-6 端口化，从实现类内嵌类迁到领域层）。
 *
 * <p>原为 {@code ImDynamicConfigService.DynamicConfig}（infrastructure 的内嵌类），
 * 字段、各档位 {@code apply*Scale} 取值与 {@code toString} 口径原样保留，语义完全不变。
 * 字段可见性由 private 放宽为 public：原内嵌时外层服务类直接读私有字段（getStats/getTierComparison），
 * 搬出后为保持实现体零改动而放宽，@Getter 访问器不变。
 * advisory 字段为建议值，不回写 Hikari/Lettuce/线程池 Bean。
 */
@Getter
public class ImDynamicConfig {
    // SSE配置
    public int maxSseConnections;
    public int maxSseConnectionsPerUser;
    public int sseAsyncSendThreads;

    // WebSocket配置
    public int maxWebSocketConnections;
    public int webSocketSendThreadsPerUser;

    // —— 以下为 advisory（建议值），不回写外部连接池 ——
    /** 建议值，未应用到 Hikari */
    @Deprecated
    public int dbMaxPoolSize;
    /** 建议值，未应用到 Hikari */
    @Deprecated
    public int dbMinIdle;

    /** 建议值，未应用到 Lettuce */
    @Deprecated
    public int redisLettuceMaxActive;
    /** 建议值，未应用到 Lettuce */
    @Deprecated
    public int redisLettuceMaxIdle;
    /** 建议值，未应用到 Redisson */
    @Deprecated
    public int redissonPoolSize;

    // 线程池建议值（imBroadcastExecutor 等为启动期固定，不随档位热更新）
    public int messageExecutorCoreThreads;
    public int messageExecutorMaxThreads;
    public int messageExecutorQueueSize;

    public int broadcastExecutorCoreThreads;
    public int broadcastExecutorMaxThreads;
    public int broadcastExecutorQueueSize;

    // 背压配置
    public int maxTotalPending;
    public int maxPendingPerUser;
    public int maxPushesPerUserPerSecond;

    // 限流配置
    public int sendRateLimiterPermits;
    public long rateLimitTimeoutMs;

    public ImDynamicConfig() {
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