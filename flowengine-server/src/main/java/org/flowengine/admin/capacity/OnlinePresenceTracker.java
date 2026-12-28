package org.flowengine.admin.capacity;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.system.service.impl.FaultInjectionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 在线人数统计器。
 *
 * <p><b>为什么不直接每请求写 Redis</b>：5000 并发下每请求一次 Redis 写入会先把 Redis 打满。
 * 这里只在节点内存维护「用户 → 最后活跃时间」，由调度线程每秒本地统计；上报与跨节点汇总走
 * 独立守护线程（每 {@code online-report-interval-ms} 一次：写本节点 key（带 TTL，宕机自动过期）
 * + SCAN 汇总各节点），**Redis 慢或不可用都不会阻塞每秒一次的 AIMD 调节线程**，汇总失败自动回退本节点数值。</p>
 */
@Slf4j
@Component
public class OnlinePresenceTracker {

    /** 在线/活跃人数快照 */
    public record Snapshot(long online, long active) {
        public static final Snapshot EMPTY = new Snapshot(0, 0);
    }

    private final CapacityProperties props;

    /** userId -> 最后活跃时间（毫秒） */
    private final ConcurrentHashMap<Long, Long> activeAt = new ConcurrentHashMap<>();

    /** 节点唯一标识：主机名 + 进程号，同机多实例不互相覆盖 */
    private final String nodeId = buildNodeId();

    private volatile Snapshot local = Snapshot.EMPTY;
    /** 跨节点汇总结果；null 表示尚未完成首次汇总（此时回退本节点数值） */
    private volatile Snapshot global;
    private volatile long lastRedisWarnAt;
    private ScheduledExecutorService scheduler;
    /** GS-02 WP-6 redis 故障注入：可选依赖，未装配/未开启/未注入时 Redis 上报与汇总行为完全不变。 */
    private volatile FaultInjectionService faultInjection;

    public OnlinePresenceTracker(CapacityProperties props) {
        this.props = props;
    }

    @Autowired(required = false)
    public void setFaultInjection(FaultInjectionService faultInjection) {
        this.faultInjection = faultInjection;
    }

    @PostConstruct
    void start() {
        if (!props.isEnabled() || scheduler != null) {
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "capacity-presence");
            t.setDaemon(true);
            return t;
        });
        long interval = Math.max(1000L, props.getOnlineReportIntervalMs());
        scheduler.scheduleWithFixedDelay(this::safeReport, interval, interval, TimeUnit.MILLISECONDS);
    }

    @PreDestroy
    void stop() {
        ScheduledExecutorService s = scheduler;
        if (s != null) {
            s.shutdownNow();
        }
    }

    /** 记录一次已鉴权用户的活跃（拦截器每次请求调用，纯内存写） */
    public void touch(Long userId) {
        if (userId == null) {
            return;
        }
        activeAt.put(userId, System.currentTimeMillis());
    }

    /** 重新统计本节点在线/活跃人数，并清理超出在线窗口的过期条目。由容量调度线程每秒调用 */
    public void refreshLocal() {
        long now = System.currentTimeMillis();
        long onlineCut = now - props.getOnlineWindowSeconds() * 1000L;
        long activeCut = now - props.getActiveWindowSeconds() * 1000L;
        long online = 0;
        long active = 0;
        var it = activeAt.entrySet().iterator();
        while (it.hasNext()) {
            long t = it.next().getValue();
            if (t < onlineCut) {
                it.remove();
                continue;
            }
            online++;
            if (t >= activeCut) {
                active++;
            }
        }
        local = new Snapshot(online, active);
    }

    /**
     * 全局快照：只读内存缓存（不触发 Redis 访问），始终与本节点最新值取大，
     * 覆盖「尚未到下次汇总」以及「Redis 不可用」两种场景。
     */
    public Snapshot snapshot() {
        Snapshot g = global;
        Snapshot l = local;
        if (g == null) {
            return l;
        }
        return new Snapshot(Math.max(g.online(), l.online()), Math.max(g.active(), l.active()));
    }

    /** 当前全局在线人数（只读内存值，供指标抓取） */
    public long onlineCount() {
        Snapshot g = global;
        Snapshot l = local;
        return Math.max(g == null ? 0 : g.online(), l.online());
    }

    /** 当前全局活跃人数（只读内存值，供指标抓取） */
    public long activeCount() {
        Snapshot g = global;
        Snapshot l = local;
        return Math.max(g == null ? 0 : g.active(), l.active());
    }

    private void safeReport() {
        try {
            report();
            refreshGlobal();
        } catch (Throwable t) {
            log.warn("[capacity] 在线人数上报/汇总异常（已跳过本次，下一周期重试）: {}", t.toString());
        }
    }

    /** 上报本节点在线人数到 Redis（带 TTL）；失败只降级告警，不抛异常 */
    private void report() {
        Snapshot s = local;
        if (redisFaultActive()) {
            // 注入 redis 故障：等同于 Redis 不可用，跳过上报（本地内存统计不受影响）
            return;
        }
        try {
            String key = props.getRedisKeyPrefix() + "node:" + nodeId;
            RedisUtils.setCacheObject(key, s.online() + ":" + s.active(),
                    props.getNodeTtlSeconds(), TimeUnit.SECONDS);
            lastRedisWarnAt = 0;
        } catch (Exception e) {
            warnRedis(e);
        }
    }

    /** 从 Redis SCAN 汇总全部节点；失败回退本节点数值 */
    private void refreshGlobal() {
        Snapshot localNow = local;
        if (redisFaultActive()) {
            // 注入 redis 故障：按既有「Redis 不可用」降级语义回退本节点统计
            global = localNow;
            return;
        }
        long online = 0;
        long active = 0;
        try {
            Set<String> keys = RedisUtils.keys(props.getRedisKeyPrefix() + "node:*");
            for (String key : keys) {
                long[] v = parse(RedisUtils.getCacheObject(key));
                if (v == null) {
                    continue;
                }
                online += v[0];
                active += v[1];
            }
            lastRedisWarnAt = 0;
        } catch (Exception e) {
            warnRedis(e);
            online = 0;
            active = 0;
        }
        global = new Snapshot(Math.max(online, localNow.online()), Math.max(active, localNow.active()));
    }

    /** 解析 {@code "online:active"}，格式非法返回 null */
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
            long online = Long.parseLong(v.substring(0, p));
            long active = Long.parseLong(v.substring(p + 1));
            return new long[]{Math.max(0, online), Math.max(0, active)};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void warnRedis(Exception e) {
        long now = System.currentTimeMillis();
        if (now - lastRedisWarnAt >= 60_000L) {
            lastRedisWarnAt = now;
            log.warn("[capacity] 在线人数 Redis 上报/汇总失败，已降级为本节点统计: {}", e.toString());
        }
    }

    /** GS-02 WP-6：redis 注入是否激活；激活时可选模拟延迟（delayMs，上限 2s）后视为 Redis 不可用。 */
    private boolean redisFaultActive() {
        FaultInjectionService fi = faultInjection;
        if (fi == null) {
            return false;
        }
        FaultInjectionService.ActiveFault fault = fi.active(FaultInjectionService.TYPE_REDIS);
        if (fault == null) {
            return false;
        }
        long delayMs = fault.longParam("delayMs", 0L);
        if (delayMs > 0) {
            try {
                Thread.sleep(Math.min(delayMs, 2000L));
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
        }
        // 20261227-chenweihua：真实进入 Redis 不可用降级路径时上报观测，供状态端点/压测脚本读取真实降级路径
        fi.recordObservation(FaultInjectionService.TYPE_REDIS, "degradeActivated", true);
        fi.recordObservation(FaultInjectionService.TYPE_REDIS, "degradePath", "presence-local-fallback");
        return true;
    }

    private static String buildNodeId() {
        String host;
        try {
            host = InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            host = System.getenv().getOrDefault("HOSTNAME", "node");
        }
        String clean = (host == null || host.isBlank() ? "node" : host).replaceAll("[^A-Za-z0-9._-]", "_");
        return clean + "-" + ProcessHandle.current().pid();
    }
}