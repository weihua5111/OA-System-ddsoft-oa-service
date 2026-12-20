package org.flowengine.admin.capacity;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.redis.utils.RedisUtils;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 集群长连接数汇总。
 *
 * <p><b>为什么不让本模块直接读 IM 的连接表</b>：连接表在各节点进程内存里，跨节点必须走 Redis。
 * 各节点每 {@code online-report-interval-ms} 把本机连接数写进两路 Redis 键（都带 TTL，宕机自动过期）：</p>
 * <ul>
 *   <li>{@code <redisKeyPrefix>conn:<instanceId>}：IM 的 WS + SSE，由 IM 侧上报器写；</li>
 *   <li>{@code <redisKeyPrefix>pubconn:<instanceId>}：公共业务 WS + 公共 SSE，由
 *       {@link PublicConnectionReporter} 写。</li>
 * </ul>
 *
 * <p>本类只做汇总相加，<b>与上报侧之间只有 Redis 键契约、没有编译期依赖</b>。</p>
 *
 * <p>连接数与在线人数是两个口径：同一个人开 8 个标签页就是 8 条连接、1 个在线用户。
 * 混用会让阶梯判断失真，因此这里单独统计。</p>
 *
 * <p>20261219-chenweihua：原先只汇总 IM 那一路，而前端每个标签页会同时开公共 WS、公共 SSE、
 * IM 那一条通道，等于每个标签页固定漏计公共 WS + 公共 SSE 两条——预警会在真正打满之后才响。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ConnectionCountTracker {

    /** IM 通道键后缀（由 IM 侧上报器写） */
    private static final String IM_KEY_SUFFIX = "conn:";
    /** 公共通道键后缀（由 {@link PublicConnectionReporter} 写） */
    private static final String PUBLIC_KEY_SUFFIX = "pubconn:";

    private final CapacityProperties props;

    /**
     * @param ws       集群 WebSocket 连接数（IM + 公共）
     * @param sse      集群 SSE 连接数（IM + 公共）
     * @param nodes    本次汇总到的节点数（两路键各自节点数取较大者，避免同一节点被重复计数）
     * @param degraded 汇总失败（Redis 不可用），此时数值为上一次成功值或 0
     */
    public record Snapshot(long ws, long sse, int nodes, boolean degraded) {

        public long total() {
            return ws + sse;
        }
    }

    private volatile Snapshot global = new Snapshot(0, 0, 0, true);
    private volatile long lastRedisWarnAt;
    private ScheduledExecutorService scheduler;

    @PostConstruct
    void start() {
        if (!props.isEnabled() || scheduler != null) {
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "capacity-connections");
            t.setDaemon(true);
            return t;
        });
        long interval = Math.max(1000L, props.getOnlineReportIntervalMs());
        scheduler.scheduleWithFixedDelay(this::safeRefresh, interval, interval, TimeUnit.MILLISECONDS);
    }

    @PreDestroy
    void stop() {
        ScheduledExecutorService s = scheduler;
        if (s != null) {
            s.shutdownNow();
        }
    }

    /** 只读内存缓存，不触发 Redis 访问 */
    public Snapshot snapshot() {
        return global;
    }

    private void safeRefresh() {
        try {
            refresh();
        } catch (Throwable t) {
            log.warn("[capacity] 长连接数汇总异常（已跳过本次，下一周期重试）: {}", t.toString());
        }
    }

    private void refresh() {
        try {
            long[] im = sum(props.getRedisKeyPrefix() + IM_KEY_SUFFIX + "*");
            long[] pub = sum(props.getRedisKeyPrefix() + PUBLIC_KEY_SUFFIX + "*");
            global = new Snapshot(im[0] + pub[0], im[1] + pub[1],
                    (int) Math.max(im[2], pub[2]), false);
            lastRedisWarnAt = 0;
        } catch (Exception e) {
            long now = System.currentTimeMillis();
            if (now - lastRedisWarnAt >= 60_000L) {
                lastRedisWarnAt = now;
                log.warn("[capacity] 长连接数汇总失败，沿用上一次数值: {}", e.toString());
            }
            Snapshot last = global;
            global = new Snapshot(last.ws(), last.sse(), last.nodes(), true);
        }
    }

    /**
     * 汇总一路键。
     *
     * @return {@code [ws, sse, 节点数]}；格式非法的键跳过，不计入节点数
     */
    private static long[] sum(String pattern) {
        long ws = 0;
        long sse = 0;
        int nodes = 0;
        Set<String> keys = RedisUtils.keys(pattern);
        for (String key : keys) {
            long[] v = parse(RedisUtils.getCacheObject(key));
            if (v == null) {
                continue;
            }
            ws += v[0];
            sse += v[1];
            nodes++;
        }
        return new long[]{ws, sse, nodes};
    }

    /** 解析 {@code "ws:sse"}，格式非法返回 null */
    private static long[] parse(Object raw) {
        if (raw == null) {
            return null;
        }
        String v = raw.toString();
        int p = v.indexOf(':');
        if (p <= 0 || p == v.length() - 1) {
            return null;
        }
        try {
            return new long[]{Math.max(0, Long.parseLong(v.substring(0, p))),
                    Math.max(0, Long.parseLong(v.substring(p + 1)))};
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
