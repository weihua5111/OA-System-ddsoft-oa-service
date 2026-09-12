package org.flowengine.infrastructure.im.config;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.im.config.ImPushBackPressureService.BackPressureStats;
import org.flowengine.infrastructure.im.config.ImPushMetricsService.PushMetricsSnapshot;
import org.flowengine.infrastructure.im.config.ImWebSocketMetrics.ImMetricsSnapshot;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * FlowEngine IM 推送统计控制器（运维）
 * <p>
 * 20260912：仅运维可看集群连接/背压；{@code monitor:im:stats} 或已有 {@code monitor:websocket:list}。
 * <p>
 * 接口说明：
 * - GET /fe/im/push/stats/websocket - WebSocket 连接统计
 * - GET /fe/im/push/stats/sse - SSE 连接统计
 * - GET /fe/im/push/stats/push - 消息推送统计
 * - GET /fe/im/push/stats/backpressure - 背压统计
 * - GET /fe/im/push/stats/all - 全部统计数据
 * - GET /fe/im/push/stats/health - 健康概览
 *
 * @author ChenWeihua
 * @since 2026-04-06
 */
@RestController
@RequestMapping("/fe/im/push/stats")
@RequiredArgsConstructor
@Slf4j
@SaCheckPermission(value = {"monitor:im:stats", "monitor:websocket:list"}, mode = SaMode.OR)
public class ImPushStatsController {

    private final ImWebSocketMetrics webSocketMetrics;
    private final ImPushMetricsService pushMetrics;
    private final ImPushBackPressureService backPressureService;
    private final ImRealtimePushService realtimePushService;
    private final ImWebSocketSessionRegistry wsSessionRegistry;

    /**
     * 获取WebSocket 连接统计
     */
    @GetMapping("/websocket")
    public Map<String, Object> getWebSocketStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("activeConnections", webSocketMetrics.getActiveWebSocketConnections());
        stats.put("timestamp", System.currentTimeMillis());
        return Map.of(
            "code", 200,
            "msg", "success",
            "data", stats
        );
    }

    /**
     * 获取SSE 连接统计
     */
    @GetMapping("/sse")
    public Map<String, Object> getSseStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("activeConnections", webSocketMetrics.getActiveSseConnections());
        stats.put("timestamp", System.currentTimeMillis());
        return Map.of(
            "code", 200,
            "msg", "success",
            "data", stats
        );
    }

    /**
     * 获取消息推送统计
     */
    @GetMapping("/push")
    public Map<String, Object> getPushStats() {
        PushMetricsSnapshot snapshot = pushMetrics.getSnapshot();

        Map<String, Object> latencyStats = new HashMap<>();
        Map<String, Object> latSnapshot = snapshot.pushLatencySnapshot();
        latencyStats.put("count", latSnapshot.get("count"));
        latencyStats.put("totalTime", latSnapshot.get("totalTime"));
        latencyStats.put("max", latSnapshot.get("max"));

        Map<String, Object> stats = new HashMap<>();
        stats.put("currentPending", snapshot.currentPending());
        stats.put("peakPending", snapshot.peakPending());
        stats.put("backlogDurationMs", snapshot.backlogDurationMs());
        stats.put("latency", latencyStats);
        stats.put("memoryUsedMB", snapshot.memoryUsedMB());
        stats.put("memoryMaxMB", snapshot.memoryMaxMB());
        stats.put("timestamp", System.currentTimeMillis());

        return Map.of(
            "code", 200,
            "msg", "success",
            "data", stats
        );
    }

    /**
     * 获取背压统计
     */
    @GetMapping("/backpressure")
    public Map<String, Object> getBackPressureStats() {
        BackPressureStats stats = backPressureService.getStats();

        Map<String, Object> data = new HashMap<>();
        data.put("currentPending", stats.currentPending());
        data.put("peakPending", stats.peakPending());
        data.put("maxPending", stats.maxPending());
        data.put("usagePercent", String.format("%.2f%%", stats.usagePercent()));
        data.put("blockedUsers", stats.blockedUsers());
        data.put("triggerCount", stats.triggerCount());
        data.put("activeUserCount", stats.activeUserCount());
        data.put("timestamp", System.currentTimeMillis());

        return Map.of(
            "code", 200,
            "msg", "success",
            "data", data
        );
    }

    /**
     * 获取所有统计数据
     */
    @GetMapping("/all")
    public Map<String, Object> getAllStats() {
        // WebSocket 指标快照
        ImMetricsSnapshot wsSnapshot = webSocketMetrics.getSnapshot();

        // 推送指标快照
        PushMetricsSnapshot pushSnapshot = pushMetrics.getSnapshot();

        // 背压统计指标
        BackPressureStats bpStats = backPressureService.getStats();

        // 合并统计数据
        Map<String, Object> allStats = new HashMap<>();

        // WebSocket/SSE 连接统计
        Map<String, Object> connectionStats = new HashMap<>();
        connectionStats.put("websocketActive", wsSnapshot.activeWebSocketConnections());
        connectionStats.put("sseActive", wsSnapshot.activeSseConnections());
        connectionStats.put("totalActive", wsSnapshot.activeWebSocketConnections() + wsSnapshot.activeSseConnections());
        allStats.put("connections", connectionStats);

        // 消息推送统计
        Map<String, Object> pushStats = new HashMap<>();
        pushStats.put("currentPending", pushSnapshot.currentPending());
        pushStats.put("peakPending", pushSnapshot.peakPending());
        pushStats.put("backlogDurationMs", pushSnapshot.backlogDurationMs());
        pushStats.put("memoryUsedMB", pushSnapshot.memoryUsedMB());
        pushStats.put("memoryMaxMB", pushSnapshot.memoryMaxMB());
        pushStats.put("memoryUsagePercent", String.format("%.2f%%",
            (pushSnapshot.memoryUsedMB() * 100.0) / pushSnapshot.memoryMaxMB()));
        allStats.put("push", pushStats);

        // 背压统计
        Map<String, Object> bpStatsMap = new HashMap<>();
        bpStatsMap.put("currentPending", bpStats.currentPending());
        bpStatsMap.put("peakPending", bpStats.peakPending());
        bpStatsMap.put("maxPending", bpStats.maxPending());
        bpStatsMap.put("usagePercent", String.format("%.2f%%", bpStats.usagePercent()));
        bpStatsMap.put("blockedUsers", bpStats.blockedUsers());
        bpStatsMap.put("triggerCount", bpStats.triggerCount());
        bpStatsMap.put("activeUserCount", bpStats.activeUserCount());
        allStats.put("backpressure", bpStatsMap);

        // 实时通道 + 注册表（分键避免字段覆盖）
        allStats.put("realtime", realtimePushService.getStats());
        allStats.put("wsRegistry", wsSessionRegistry.getStats());

        allStats.put("timestamp", System.currentTimeMillis());

        return Map.of(
            "code", 200,
            "msg", "success",
            "data", allStats
        );
    }

    /**
     * 健康检查接口
     */
    @GetMapping("/health")
    public Map<String, Object> health() {
        BackPressureStats bpStats = backPressureService.getStats();

        // 判断健康状态
        String status = "healthy";
        if (bpStats.usagePercent() > 80) {
            status = "warning";
        }
        if (bpStats.usagePercent() > 95 || bpStats.blockedUsers() > 100) {
            status = "critical";
        }

        Map<String, Object> health = new HashMap<>();
        health.put("status", status);
        health.put("totalConnections", webSocketMetrics.getTotalActiveConnections());
        health.put("backpressureUsage", String.format("%.2f%%", bpStats.usagePercent()));
        health.put("blockedUsers", bpStats.blockedUsers());

        return Map.of(
            "code", 200,
            "msg", status,
            "data", health
        );
    }
}
