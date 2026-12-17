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
 *   <li><b>在线人数</b>（{@link #tiers} 阶梯）只决定「单节点准入上限」与「单用户配额」，<b>绝不放大 Hikari 连接池</b>；</li>
 *   <li><b>准入并发</b>由 {@link AdaptiveCapacityController} 的 AIMD 反馈环在
 *       [{@code minLimit}, 当前阶梯上限] 之间按延迟/错误率动态调整（真正打到数据库的并发）；</li>
 *   <li><b>超限请求</b>：全局超准入在 L1 过滤器直接 429，超单用户配额在 L2 拦截器 429，均带 {@code Retry-After}。</li>
 * </ol>
 */
@Data
@Component
@ConfigurationProperties(prefix = "flowengine.capacity")
public class CapacityProperties {

    /** 总开关：false 时 L1/L2 均放行，等同于未启用 */
    private boolean enabled = true;

    /** AIMD 允许的最小准入并发（过载保护下限，避免打穿到 0） */
    private int minLimit = 32;

    /** AIMD 允许的最大准入并发，同时作为启动初始值（首个 tick 会夹到当前阶梯上限） */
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

    /** 不做准入与单用户配额校验的路径（PathPattern 语义，支持 \/**） */
    private List<String> excludePaths = new ArrayList<>(List.of(
            "/actuator/**", "/error", "/favicon.ico", "/doc.html", "/swagger-ui/**",
            "/v3/api-docs/**", "/webjars/**",
            // 长连接握手只占瞬时并发，避免被准入拒绝导致客户端重连风暴
            "/resource/websocket", "/ws-im-native/websocket/**", "/ws-redis/cli",
            "/studio/collab", "/ws/config", "/oa/task/ws"));

    /**
     * 在线人数阶梯：按 {@code onlineThreshold} 匹配，取 {@code 在线人数 >= threshold} 的最高档。
     * 默认口径面向 30000 在线 / 5000 峰值并发。
     */
    private List<Tier> tiers = new ArrayList<>(List.of(
            new Tier(0, 800, 16, 20),
            new Tier(5000, 600, 8, 10),
            new Tier(15000, 500, 4, 6),
            new Tier(30000, 500, 2, 4)));

    /**
     * 单个阶梯档位。
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Tier {

        /** 生效的在线人数下限 */
        private int onlineThreshold;

        /** 单节点全局准入并发上限 */
        private int maxInFlight;

        /** 单用户在途并发上限（<=0 表示不限制） */
        private int perUserConcurrency;

        /** 单用户每秒请求速率上限（令牌桶，<=0 表示不限制） */
        private double perUserRatePerSecond;
    }
}