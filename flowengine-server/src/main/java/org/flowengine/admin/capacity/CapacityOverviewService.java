package org.flowengine.admin.capacity;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 后台容量总览组装。
 *
 * <p>依赖：CapacityProperties（容量档与阶梯）、AdaptiveCapacityController（准入与采样）、
 * OnlinePresenceTracker（在线人数）、ConnectionCountTracker（连接数）、CapacityAlertEvaluator（预警）。
 * 被依赖：CapacityController。
 * 约束：只做只读组装，不改任何调节状态；数字全部取内存快照，不在请求链路里访问 Redis。</p>
 */
@Component
@RequiredArgsConstructor
public class CapacityOverviewService {

    private final CapacityProperties props;
    private final AdaptiveCapacityController controller;
    private final OnlinePresenceTracker presence;
    private final ConnectionCountTracker connections;
    private final CapacityAlertEvaluator evaluator;

    public Map<String, Object> overview() {
        ConnectionCountTracker.Snapshot conn = connections.snapshot();
        AdaptiveCapacityController.WindowStats stats = controller.windowStats();
        CapacityProperties.Tier tier = controller.currentTier();
        List<CapacityAlertEvaluator.Alert> alerts = evaluator.evaluate();

        Map<String, Object> capacity = new LinkedHashMap<>();
        capacity.put("nodes", props.getNodes());
        capacity.put("nodeMaxInFlight", props.getMaxLimit());
        capacity.put("nodeMaxConnections", props.getNodeMaxConnections());
        capacity.put("connectionsPerUser", props.getConnectionsPerUser());
        capacity.put("clusterMaxInFlight", evaluator.clusterMaxInFlight());
        capacity.put("clusterMaxConnections", evaluator.clusterMaxConnections());
        capacity.put("suggestedNodes", evaluator.suggestedNodes());

        Map<String, Object> runtime = new LinkedHashMap<>();
        runtime.put("online", presence.onlineCount());
        runtime.put("active", presence.activeCount());
        runtime.put("inFlight", controller.inFlight());
        runtime.put("limit", controller.currentLimit());
        runtime.put("tierMaxInFlight", controller.currentTierMaxInFlight());
        runtime.put("rejectedTotal", controller.rejectedTotal());
        runtime.put("avgLatencyMs", Math.round(stats.avgLatencyMs()));
        runtime.put("errorRate", stats.errorRate());
        runtime.put("windowSamples", stats.samples());

        Map<String, Object> connection = new LinkedHashMap<>();
        connection.put("ws", conn.ws());
        connection.put("sse", conn.sse());
        connection.put("total", conn.total());
        connection.put("nodes", conn.nodes());
        connection.put("degraded", conn.degraded());
        connection.put("forecast", evaluator.forecastConnections());

        Map<String, Object> tierInfo = new LinkedHashMap<>();
        tierInfo.put("onlineThreshold", tier == null ? 0 : tier.getOnlineThreshold());
        tierInfo.put("perUserConcurrency", tier == null ? 0 : tier.getPerUserConcurrency());
        tierInfo.put("perUserRatePerSecond", tier == null ? 0d : tier.getPerUserRatePerSecond());
        tierInfo.put("atTopTier", controller.atTopTier());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("enabled", props.isEnabled());
        result.put("capacity", capacity);
        result.put("runtime", runtime);
        result.put("connections", connection);
        result.put("tier", tierInfo);
        result.put("alerts", alerts);
        result.put("generatedAt", System.currentTimeMillis());
        return result;
    }

    /** 阶梯表：后台展示「在线人数 → 单用户配额」的对应关系，便于运维核对配置是否生效 */
    public List<Map<String, Object>> tiers() {
        return props.getTiers().stream()
                .filter(java.util.Objects::nonNull)
                .map(t -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("onlineThreshold", t.getOnlineThreshold());
                    row.put("maxInFlight", t.getMaxInFlight());
                    row.put("perUserConcurrency", t.getPerUserConcurrency());
                    row.put("perUserRatePerSecond", t.getPerUserRatePerSecond());
                    return row;
                })
                .toList();
    }
}
