package org.flowengine.admin.capacity;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 容量预警规则。
 *
 * <p>只读运行时快照，不改任何调节状态。预警分两类：<b>实际占用</b>（连接数、在途并发已经逼近上限）
 * 与<b>提前量</b>（按当前在线人数 × 每用户连接数推算的连接数），后者是为了在真正打满之前就提示加机器。</p>
 *
 * <p>20261219-chenweihua：容量档（节点数、单节点上限）只能靠部署侧改，阶梯不会自动扩容；
 * 因此每条超限预警都必须带「建议加到几台」这类可执行动作，否则后台只会一直红着。</p>
 */
@Component
@RequiredArgsConstructor
public class CapacityAlertEvaluator {

    public static final String LEVEL_INFO = "INFO";
    public static final String LEVEL_WARN = "WARN";
    public static final String LEVEL_CRITICAL = "CRITICAL";

    /**
     * @param level      INFO / WARN / CRITICAL
     * @param code       稳定标识，前端据此做分组与去重
     * @param title      一句话现象
     * @param detail     关键数字
     * @param suggestion 可执行动作（加机器 / 改配置 / 排查）
     */
    public record Alert(String level, String code, String title, String detail, String suggestion) {
    }

    private final CapacityProperties props;
    private final AdaptiveCapacityController controller;
    private final OnlinePresenceTracker presence;
    private final ConnectionCountTracker connections;

    /** 集群准入并发总上限 */
    public long clusterMaxInFlight() {
        return (long) Math.max(1, props.getMaxLimit()) * Math.max(1, props.getNodes());
    }

    /** 集群长连接总上限 */
    public long clusterMaxConnections() {
        return (long) Math.max(1, props.getNodeMaxConnections()) * Math.max(1, props.getNodes());
    }

    /** 按当前在线人数推算的连接数 */
    public long forecastConnections() {
        return presence.onlineCount() * Math.max(1, props.getConnectionsPerUser());
    }

    /** 承载当前在线人数所需的节点数（取连接数与在途两条约束的较大者） */
    public int suggestedNodes() {
        long forecast = forecastConnections();
        int byConnections = (int) Math.ceil(forecast / (double) Math.max(1, props.getNodeMaxConnections()));
        long peakInFlight = Math.max(controller.inFlight(), controller.currentLimit());
        int byInFlight = (int) Math.ceil(peakInFlight / (double) Math.max(1, props.getMaxLimit()));
        return Math.max(1, Math.max(byConnections, byInFlight));
    }

    public List<Alert> evaluate() {
        List<Alert> alerts = new ArrayList<>();
        CapacityProperties.Alert threshold = props.getAlert();
        ConnectionCountTracker.Snapshot conn = connections.snapshot();
        long online = presence.onlineCount();

        long connCapacity = clusterMaxConnections();
        if (connCapacity > 0 && !conn.degraded()) {
            String level = levelOf(conn.total() / (double) connCapacity);
            if (level != null) {
                alerts.add(new Alert(level, "CONNECTION_USAGE",
                        "长连接数接近集群上限",
                        String.format("实际 %d 条 / 上限 %d 条（%d 节点 × %d）",
                                conn.total(), connCapacity, props.getNodes(), props.getNodeMaxConnections()),
                        String.format("建议把节点数从 %d 提到 %d，或先降每用户连接数（当前按 %d 条/人推算）",
                                props.getNodes(), suggestedNodes(), props.getConnectionsPerUser())));
            }
        }

        long forecast = forecastConnections();
        if (connCapacity > 0) {
            String level = levelOf(forecast / (double) connCapacity);
            if (level != null) {
                alerts.add(new Alert(level, "CONNECTION_FORECAST",
                        "按当前在线人数推算的连接数将超出容量",
                        String.format("在线 %d 人 × %d 条/人 = %d 条 / 上限 %d 条",
                                online, props.getConnectionsPerUser(), forecast, connCapacity),
                        String.format("建议把节点数提到 %d；或推动前端合并长连接（每用户连接数是最大杠杆）",
                                suggestedNodes())));
            }
        }

        int limit = Math.max(1, controller.currentLimit());
        String inFlightLevel = levelOf(controller.inFlight() / (double) limit);
        if (inFlightLevel != null) {
            alerts.add(new Alert(inFlightLevel, "IN_FLIGHT_USAGE",
                    "本节点在途并发接近准入上限",
                    String.format("在途 %d / 当前准入上限 %d（容量档上限 %d）",
                            controller.inFlight(), limit, props.getMaxLimit()),
                    "已接近限流线，超限请求会收到 429；持续则提高 maxLimit 或增加节点"));
        }

        AdaptiveCapacityController.WindowStats stats = controller.windowStats();
        if (stats.samples() >= props.getMinSamples()) {
            if (stats.avgLatencyMs() > threshold.getLatencyWarnMs()) {
                alerts.add(new Alert(LEVEL_WARN, "LATENCY",
                        "平均响应时间超出预警线",
                        String.format("最近 %d 秒平均 %.0fms（预警线 %dms，目标 %dms）",
                                props.getWindowSeconds(), stats.avgLatencyMs(),
                                threshold.getLatencyWarnMs(), props.getTargetLatencyMs()),
                        "AIMD 已在自动收紧准入；请查慢 SQL 与热点接口，必要时加节点"));
            }
            if (stats.errorRate() > threshold.getErrorRateWarn()) {
                alerts.add(new Alert(LEVEL_CRITICAL, "ERROR_RATE",
                        "5xx 错误率超出预警线",
                        String.format("最近 %d 秒错误率 %.2f%%（预警线 %.2f%%）",
                                props.getWindowSeconds(), stats.errorRate() * 100, threshold.getErrorRateWarn() * 100),
                        "先看应用日志定位异常接口；错误率不降说明是容量问题而非偶发"));
            }
        }

        if (threshold.isTopTierWarn() && controller.atTopTier()) {
            alerts.add(new Alert(LEVEL_INFO, "TOP_TIER",
                    "已处于最高保护档",
                    String.format("在线 %d 人，单用户配额已收紧到最紧档（并发 %d / 速率 %.0f/s）",
                            online, controller.currentTier().getPerUserConcurrency(),
                            controller.currentTier().getPerUserRatePerSecond()),
                    "阶梯已无档可升，再涨只能靠加机器或降每用户连接数"));
        }

        if (conn.degraded()) {
            alerts.add(new Alert(LEVEL_WARN, "CONNECTION_DEGRADED",
                    "长连接数汇总失败",
                    "Redis 不可用或尚无节点上报，连接数显示为上次成功值或 0",
                    "检查 Redis 连通性；连接数缺失时预警会低估实际压力"));
        }

        return alerts;
    }

    private String levelOf(double ratio) {
        if (ratio >= props.getAlert().getCriticalRatio()) {
            return LEVEL_CRITICAL;
        }
        if (ratio >= props.getAlert().getWarnRatio()) {
            return LEVEL_WARN;
        }
        return null;
    }
}
