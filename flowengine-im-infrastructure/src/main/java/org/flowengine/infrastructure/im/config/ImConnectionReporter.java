package org.flowengine.infrastructure.im.config;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.redis.utils.RedisUtils;
import org.springframework.stereotype.Component;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 本机长连接数上报。
 *
 * <p>依赖：ImWebSocketSessionRegistry（WS 连接数）、ImSseService（SSE 连接数）、ImClusterPushBridge（实例标识）。
 * 被依赖：capacity 侧 {@code ConnectionCountTracker} 通过 Redis 键汇总。
 * 约束：<b>只写 Redis，不直接依赖 capacity 模块</b>——两边只有键契约
 * {@code oa:capacity:conn:<instanceId> = "ws:sse"}（TTL 35s，宕机自动过期），
 * 与 {@code flowengine.capacity.redis-key-prefix} 保持一致；上报失败只告警，不影响业务。</p>
 *
 * <p>20261219-chenweihua：连接数与在线人数是两个口径（同一个人开 8 个标签页 = 8 条连接、1 个在线用户），
 * 容量预警必须按连接数算，因此单独上报，不复用在线人数那条链路。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ImConnectionReporter {

    /** 与 capacity 侧 ConnectionCountTracker 的键契约，勿单方面修改 */
    private static final String KEY_PREFIX = "oa:capacity:conn:";
    private static final long TTL_SECONDS = 35L;
    private static final long INTERVAL_MS = 10_000L;

    private final ImWebSocketSessionRegistry wsRegistry;
    private final ImSseService sseService;
    private final ImClusterPushBridge clusterPushBridge;

    private ScheduledExecutorService scheduler;
    private volatile long lastWarnAt;

    @PostConstruct
    public void start() {
        if (scheduler != null) {
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "im-connection-reporter");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleWithFixedDelay(this::safeReport, INTERVAL_MS, INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    @PreDestroy
    public void stop() {
        ScheduledExecutorService s = scheduler;
        if (s != null) {
            s.shutdownNow();
        }
    }

    private void safeReport() {
        try {
            String key = KEY_PREFIX + clusterPushBridge.getInstanceId();
            RedisUtils.setCacheObject(key,
                    wsRegistry.onlineCount() + ":" + sseService.connectionCount(),
                    TTL_SECONDS, TimeUnit.SECONDS);
            lastWarnAt = 0;
        } catch (Exception e) {
            long now = System.currentTimeMillis();
            if (now - lastWarnAt >= 60_000L) {
                lastWarnAt = now;
                log.warn("[IM-Conn] 长连接数上报失败（已跳过本次，下一周期重试）: {}", e.toString());
            }
        }
    }
}
