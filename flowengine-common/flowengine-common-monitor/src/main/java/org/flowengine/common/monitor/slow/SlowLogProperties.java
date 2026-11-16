package org.flowengine.common.monitor.slow;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 慢请求 / 慢 SQL 采集配置（前缀 flowengine.slow-log）。
 *
 * <p>20261117-chenweihua：阈值口径与项目既有"100/500/1000/5000"分级保持一致，
 * 但这里只落库两类：接口整体慢（默认 1000ms）、单条 SQL 慢（默认 500ms）。
 * 更细的分级继续交给日志告警（见 SlowQueryProperties），本模块只负责"可查、可导出、可定位"。
 */
@Data
@ConfigurationProperties(prefix = "flowengine.slow-log")
public class SlowLogProperties {

    /** 总开关：关闭后拦截器整条链路短路，不付计时成本 */
    private boolean enabled = true;

    /** 接口慢阈值（ms）：请求总耗时 ≥ 该值落一条 REQUEST 记录 */
    private long requestThresholdMs = 1000L;

    /** 慢 SQL 阈值（ms）：单条 SQL ≥ 该值记入明细，并在请求级汇总中标记 */
    private long sqlThresholdMs = 500L;

    /** 写库队列容量：满了直接丢弃并打日志，绝不阻塞业务线程 */
    private int queueCapacity = 5000;

    /** 单个请求最多保留多少条慢 SQL 明细（防止循环查询把一条记录撑爆） */
    private int maxSqlDetailPerRequest = 30;

    /** 采集表保留天数：每天清理一次 */
    private int retentionDays = 7;

    /** 不采集的路径（Ant 风格），默认排除本模块自身的查询接口与长连接入口，避免"看日志的请求自己变成日志" */
    private List<String> excludePaths = new ArrayList<>(List.of(
            "/monitor/slow/**",
            "/actuator/**",
            "/error",
            "/favicon.ico",
            // 长连接：握手/推流会长时间占用连接，按其耗时落库没有意义且会刷屏
            "/websocket/**",
            "/ws/**",
            "/sse/**"
    ));
}
