package org.flowengine.admin.capacity;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.sse.core.SseEmitterManager;
import org.flowengine.common.websocket.holder.WebSocketSessionHolder;
import org.flowengine.common.websocket.utils.ServerIdUtils;
import org.springframework.stereotype.Component;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 本机<b>公共</b>长连接数上报（业务 WS {@code /resource/websocket} + 公共 SSE {@code /api/sse}）。
 *
 * <p>依赖：common-websocket 的 {@code WebSocketSessionHolder}、common-sse 的 {@code SseEmitterManager}
 * （都是静态计数入口，<b>不依赖 IM 模块</b>）。
 * 被依赖：{@link ConnectionCountTracker} 通过 Redis 键汇总。
 * 约束：只写 Redis；键契约 {@code <redisKeyPrefix>pubconn:<instanceId> = "ws:sse"}（TTL 同节点上报，
 * 宕机自动过期）；上报失败只告警，不影响业务。</p>
 *
 * <p>20261219-chenweihua：<b>为什么单独一个上报器</b>——前端 base-layout 每个标签页除了 IM 那一条
 * 连接策略（WS / SSE / 轮询互斥，正常走 WS）之外，还会固定开公共 WS 与公共 SSE 两条通道，
 * 而 {@code ImConnectionReporter} 只统计 IM 那一条。每个标签页因此固定漏计 2 条，
 * 预警会在真正打满之后才响。IM 侧不依赖 common-websocket /
 * common-sse，所以不扩它，另起一路键，汇总时相加。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PublicConnectionReporter {

    /** 键后缀，与 IM 侧的 {@code conn:} 并列，勿单方面修改 */
    private static final String KEY_SUFFIX = "pubconn:";

    private final CapacityProperties props;

    private ScheduledExecutorService scheduler;
    private volatile long lastWarnAt;

    @PostConstruct
    public void start() {
        if (!props.isEnabled() || scheduler != null) {
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "public-connection-reporter");
            t.setDaemon(true);
            return t;
        });
        long interval = Math.max(1000L, props.getOnlineReportIntervalMs());
        scheduler.scheduleWithFixedDelay(this::safeReport, interval, interval, TimeUnit.MILLISECONDS);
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
            RedisUtils.setCacheObject(props.getRedisKeyPrefix() + KEY_SUFFIX + ServerIdUtils.getServerId(),
                    WebSocketSessionHolder.totalConnections() + ":" + SseEmitterManager.connectionCount(),
                    Math.max(5, props.getNodeTtlSeconds()), TimeUnit.SECONDS);
            lastWarnAt = 0;
        } catch (Exception e) {
            long now = System.currentTimeMillis();
            if (now - lastWarnAt >= 60_000L) {
                lastWarnAt = now;
                log.warn("[capacity] 公共长连接数上报失败（已跳过本次，下一周期重试）: {}", e.toString());
            }
        }
    }
}
