package org.flowengine.common.monitor.constant;

/**
 * 性能指标常量定义
 *
 * <p>统一管理所有业务模块的 Micrometer 指标名称。
 * 命名规范：{module}.{operation}.{metric}，与 Prometheus 命名规则对齐。
 *
 * <p>模块前缀（取自 Maven artifactId 的 flowengine-{module} 部分）：
 * <ul>
 *   <li>flowengine.workflow  - 工作流模块</li>
 *   <li>flowengine.task       - 任务模块</li>
 *   <li>flowengine.oaproject - OA项目模块</li>
 *   <li>flowengine.notice     - 通知公告模块</li>
 *   <li>flowengine.im         - 即时通讯模块</li>
 *   <li>flowengine.bi         - 商业智能模块</li>
 * </ul>
 *
 * <p>指标维度：
 * <ul>
 *   <li>api.qps           - API 每秒请求数（Counter）</li>
 *   <li>api.latency       - API 响应延迟（Timer，含 P99/P95/P50 分位数）</li>
 *   <li>db.query.time     - 数据库查询耗时（Timer）</li>
 *   <li>cache.hit         - 缓存命中（Counter）</li>
 *   <li>cache.miss        - 缓存未命中（Counter）</li>
 *   <li>async.task        - 异步任务执行时长（Timer）</li>
 * </ul>
 *
 * @author 陈伟华
 */
public final class MonitorMetricsConstants {

    private MonitorMetricsConstants() {}

    // ========== 模块维度（Prometheus metric name 前缀）==========

    /**
     * 工作流模块指标前缀
     */
    public static final String MODULE_WORKFLOW = "flowengine.workflow";

    /**
     * 任务模块指标前缀
     */
    public static final String MODULE_TASK = "flowengine.task";

    /**
     * OA项目模块指标前缀
     */
    public static final String MODULE_OAPROJECT = "flowengine.oaproject";

    /**
     * 通知公告模块指标前缀
     */
    public static final String MODULE_NOTICE = "flowengine.notice";

    /**
     * 即时通讯模块指标前缀
     */
    public static final String MODULE_IM = "flowengine.im";

    /**
     * 商业智能模块指标前缀
     */
    public static final String MODULE_BI = "flowengine.bi";

    // ========== 指标维度（Prometheus metric name 后缀）==========

    /**
     * API 每秒请求数指标后缀（Counter）
     */
    public static final String METRIC_API_QPS = "api.qps";

    /**
     * API 响应延迟指标后缀（Timer，含 P50/P95/P99 分位数）
     */
    public static final String METRIC_API_LATENCY = "api.latency";

    /**
     * 数据库查询耗时指标后缀（Timer）
     */
    public static final String METRIC_DB_QUERY_TIME = "db.query.time";

    /**
     * 缓存命中指标后缀（Counter）
     */
    public static final String METRIC_CACHE_HIT = "cache.hit";

    /**
     * 缓存未命中指标后缀（Counter）
     */
    public static final String METRIC_CACHE_MISS = "cache.miss";

    /**
     * 异步任务执行时长指标后缀（Timer）
     */
    public static final String METRIC_ASYNC_TASK = "async.task";

    // ========== 标签维度==========

    /**
     * HTTP 方法标签名
     */
    public static final String TAG_METHOD = "method";

    /**
     * HTTP URI 标签名
     */
    public static final String TAG_URI = "uri";

    /**
     * HTTP 状态码标签名
     */
    public static final String TAG_STATUS = "status";

    /**
     * 模块名标签名
     */
    public static final String TAG_MODULE = "module";

    /**
     * 操作名标签名
     */
    public static final String TAG_OPERATION = "operation";

    /**
     * 缓存名称标签名
     */
    public static final String TAG_CACHE_NAME = "cache";

    /**
     * 任务类型标签名
     */
    public static final String TAG_TASK_TYPE = "taskType";
}
