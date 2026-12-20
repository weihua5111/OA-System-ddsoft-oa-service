package org.flowengine.common.monitor.slow;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 慢请求 / 慢 SQL 采集配置（前缀 flowengine.slow-log）。
 *
 * <p>：阈值口径与项目既有"100/500/1000/5000"分级保持一致，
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

    /** 页面耗时采集开关（：前端上报的页面级数据是否落 sys_slow_page */
    private boolean pageEnabled = true;

    /**
     * 页面慢阈值（ms）：页面墙上时间 ≥ 该值才落库。
     *
     * <p>服务端二次校验，不信任前端阈值——前端改常量也进不来低于此值的记录。
     * 默认 2000ms：单接口 1000ms 以下不会进慢日志，这里正好补上"多条请求拼起来慢"的区间。
     */
    private long pageThresholdMs = 2000L;

    /** 单个请求最多保留多少条慢 SQL 明细（防止循环查询把一条记录撑爆） */
    private int maxSqlDetailPerRequest = 30;

    /**
     * 20261219-chenweihua：慢请求告警开关。
     *
     * <p>默认关闭，避免未配置通知渠道（钉钉等）的环境里"一慢就发"；
     * 开启后由 SlowLogWriter 在落库成功后按 alertThresholdMs 触发 AlertNotifier。
     */
    private boolean alertEnabled = false;

    /** 20261219-chenweihua：慢请求告警阈值（ms）：log_type=REQUEST 且 total_ms ≥ 该值时触发告警 */
    private long alertThresholdMs = 5000L;

    /** 20261219-chenweihua：同接口告警去重窗口（ms）：同一 uri 在该窗口内只告警一次，防止故障期刷屏 */
    private long alertDedupeWindowMs = 60000L;

    /**
     * 浏览器超时上报开关：默认开启，保证前端出现的每一条超时提示都能在慢日志里追溯到。
     *
     * <p>与 requestThresholdMs 无关——这里不做耗时二次过滤，前端判成超时的就落库。
     */
    private boolean clientTimeoutEnabled = true;

    /** 采集表保留天数：每天清理一次 */
    private int retentionDays = 7;

    /** 不采集的路径（Ant 风格），默认排除本模块自身的查询接口与长连接入口，避免"看日志的请求自己变成日志" */
    private List<String> excludePaths = new ArrayList<>(List.of(
            "/monitor/slow/**",
            "/actuator/**",
            "/error",
            "/favicon.ico",
            // 接口文档生成是「按需实时拼装全量 OpenAPI」的重活，
            // 实测单次 79~142s 且零 SQL，占着一个 Tomcat 线程两分钟。
            // 它是调试入口而不是业务请求，记进慢日志只会把真实慢接口挤出首页，故排除。
            "/v3/api-docs/**",
            "/v3/api-docs.yaml",
            "/swagger-ui/**",
            "/swagger-resources/**",
            "/doc.html",
            "/webjars/**",
            // 长连接：握手/推流会长时间占用连接，按其耗时落库没有意义且会刷屏
            "/websocket/**",
            "/ws/**",
            "/sse/**",
            // IM 长轮询：服务端最多挂起 30s 等消息，耗时是设计行为，不是慢请求；
            // 不排除会按每个客户端每 30s 一条持续刷屏（20261118）。
            "/fe/im/transport/long-poll",
            // IM 专属 SSE 建连路径不在 /sse/** 下，单独排除，避免长连接被误判为慢接口。
            "/fe/im/transport/sse/**"
    ));
}
