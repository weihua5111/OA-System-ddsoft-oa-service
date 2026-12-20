package org.flowengine.admin.capacity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 动态自适应并发容量配置（前缀 {@code flowengine.capacity}）。
 *
 * <p>三层口径彼此独立：</p>
 * <ol>
 *   <li><b>在线人数</b>（{@link #tiers} 阶梯）只决定「单用户配额」，<b>绝不放大 Hikari 连接池</b>；</li>
 *   <li><b>准入并发</b>由 {@link AdaptiveCapacityController} 的 AIMD 反馈环在
 *       [{@code minLimit}, {@code maxLimit}] 之间按延迟/错误率动态调整（真正打到数据库的并发）；</li>
 *   <li><b>超限请求</b>：全局超准入在 L1 过滤器直接 429，超单用户配额在 L2 拦截器 429，均带 {@code Retry-After}。</li>
 * </ol>
 *
 * <p><b>20261219-chenweihua</b>：拆出「容量档」与「保护档」。{@link #maxLimit}、{@link #nodes}、
 * {@link #nodeMaxConnections} 属于<b>容量档</b>——由机器规格与副本数决定，改它们等于扩容，
 * 阶梯不会自动调；{@link #tiers} 属于<b>保护档</b>——运行时随在线人数自动收紧单用户配额。
 * 预警（{@link #alert}）据此判断「是否该加机器」，避免运维误以为配了阶梯就等于自动扩容。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "flowengine.capacity")
public class CapacityProperties {

    /** 总开关：false 时 L1/L2 均放行，等同于未启用 */
    private boolean enabled = true;

    /** AIMD 允许的最小准入并发（过载保护下限，避免打穿到 0） */
    private int minLimit = 32;

    /** 单节点准入并发上限（容量档）。集群总上限 = 本值 × {@link #nodes} */
    private int maxLimit = 800;

    /** 目标平均响应时间（毫秒）：采样窗口内均值超过它则乘性减 */
    private long targetLatencyMs = 300;

    /** 乘性减系数（0~1） */
    private double decreaseFactor = 0.7;

    /** 加性增比例：每秒按当前值增长的比例，至少 +1 */
    private double increaseRatio = 0.02;

    /** 采样窗口（秒），按秒分桶滚动统计 */
    private int windowSeconds = 5;

    /** 评估所需的最小样本数；样本不足时每秒 +1 缓慢爬升至阶梯上限 */
    private int minSamples = 20;

    /** 允许的最大错误率（5xx 占比，0~1），超过则乘性减 */
    private double maxErrorRate = 0.02;

    /** 节点在线人数上报间隔（毫秒） */
    private long onlineReportIntervalMs = 10000;

    /** 在线判定窗口（秒）：窗口内有过请求的登录用户计入在线人数 */
    private int onlineWindowSeconds = 300;

    /** 活跃判定窗口（秒）：用于观测与指标（不参与阶梯匹配） */
    private int activeWindowSeconds = 60;

    /** 节点在线统计在 Redis 中的 TTL（秒），需大于上报间隔，节点宕机后自动过期 */
    private int nodeTtlSeconds = 35;

    /** Redis 键前缀 */
    private String redisKeyPrefix = "oa:capacity:";

    /** 单用户配额状态的空闲回收时间（秒） */
    private int userCacheIdleSeconds = 120;

    /** 应用节点数（容量档）。扩容时改本值，预警按「本值 × 单节点上限」判断是否该加机器 */
    private int nodes = 1;

    /** 单节点可承载的长连接数上限（容量档）。集群上限 = 本值 × {@link #nodes} */
    private int nodeMaxConnections = 30000;

    /**
     * 单用户预期长连接数。用于预警推算「当前在线人数会产生多少连接」，
     * 在连接数真正打满之前提前告警。实测口径见规划文档 §3.1。
     */
    private int connectionsPerUser = 8;

    /** 预警阈值 */
    private Alert alert = new Alert();

    /** 不做准入与单用户配额校验的路径（PathPattern 语义，支持 \/**） */
    private List<String> excludePaths = new ArrayList<>(List.of(
            "/actuator/**", "/error", "/favicon.ico", "/doc.html", "/swagger-ui/**",
            "/v3/api-docs/**", "/webjars/**",
            // 长连接握手只占瞬时并发，避免被准入拒绝导致客户端重连风暴
            "/resource/websocket", "/ws-im-native/websocket/**", "/ws-redis/cli",
            "/studio/collab", "/ws/config", "/oa/task/ws"));

    /**
     * 在线人数阶梯：按 {@code onlineThreshold} 匹配，取 {@code 在线人数 >= threshold} 的最高档。
     *
     * <p>20261219-chenweihua：阶梯不再下调单节点准入上限（那是容量档的事），只收紧「每人能用多少」。
     * 原实现在线越高准入越低（800→500），与「人越多要扛得越多」的目标方向相反。</p>
     */
    private List<Tier> tiers = new ArrayList<>(List.of(
            new Tier(0, 800, 16, 20),
            new Tier(2000, 800, 12, 15),
            new Tier(10000, 800, 8, 10),
            new Tier(30000, 800, 6, 8),
            new Tier(60000, 800, 4, 6),
            new Tier(80000, 800, 3, 4)));

    /**
     * 单个阶梯档位。
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Tier {

        /** 生效的在线人数下限 */
        private int onlineThreshold;

        /** 单节点全局准入并发上限；实际生效值还会被容量档 {@code maxLimit} 夹住 */
        private int maxInFlight;

        /** 单用户在途并发上限（<=0 表示不限制） */
        private int perUserConcurrency;

        /** 单用户每秒请求速率上限（令牌桶，<=0 表示不限制） */
        private double perUserRatePerSecond;
    }

    /**
     * 预警阈值。容量占用率达到 {@code warnRatio} 报 WARN，达到 {@code criticalRatio} 报 CRITICAL。
     */
    @Data
    @NoArgsConstructor
    public static class Alert {

        /** 容量占用率告警线 */
        private double warnRatio = 0.8;

        /** 容量占用率严重线 */
        private double criticalRatio = 0.95;

        /** 采样窗口平均耗时告警线（毫秒） */
        private long latencyWarnMs = 600;

        /** 采样窗口 5xx 错误率告警线（0~1） */
        private double errorRateWarn = 0.02;

        /** 阶梯已到最高档时是否提示扩容 */
        private boolean topTierWarn = true;
    }
}
