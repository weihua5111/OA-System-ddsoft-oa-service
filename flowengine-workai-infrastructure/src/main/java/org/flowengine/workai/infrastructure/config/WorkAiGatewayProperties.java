package org.flowengine.workai.infrastructure.config;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 模型网关弹性参数（重试/退避、限流、超时分级）。
 *
 * <p><b>默认值开箱即用且偏向安全</b>：重试次数有限（2 次）、退避有上限（8 秒）、
 * 并发与速率限流不为无限、连接/读超时不为 0。未配置任何环境变量时也能直接运行。
 *
 * <p><b>为什么用 {@code @Value} 直接读环境变量而不是只放 application.yml</b>：
 * {@code flowengine-server/src/main/resources/application.yml} 属于服务启动模块，
 * 本模块不能改它；用 {@code ${WORKAI_AI_XXX:默认值}} 直接解析环境变量，
 * 同时保留 {@code flowengine.workai.gateway.*} 作为次级覆盖入口（便于以后迁回 yml）。
 *
 * <p>字段初始值与占位符默认值保持一致：单元测试可直接 {@code new WorkAiGatewayProperties()}
 * 拿到同一套安全默认值，不依赖 Spring 上下文。
 */
@Data
@Component
public class WorkAiGatewayProperties {

    public static final int DEFAULT_RETRY_MAX_RETRIES = 2;
    public static final long DEFAULT_RETRY_INITIAL_BACKOFF_MS = 500L;
    public static final long DEFAULT_RETRY_MAX_BACKOFF_MS = 8000L;
    public static final double DEFAULT_RETRY_JITTER_RATIO = 0.2d;
    public static final int DEFAULT_RATE_LIMIT_MAX_CONCURRENT = 16;
    public static final int DEFAULT_RATE_LIMIT_PER_TENANT_MAX_CONCURRENT = 4;
    public static final int DEFAULT_RATE_LIMIT_MAX_REQUESTS_PER_MINUTE = 120;
    public static final long DEFAULT_CONNECT_TIMEOUT_MS = 10_000L;
    public static final long DEFAULT_READ_TIMEOUT_MS = 120_000L;
    public static final long DEFAULT_SLOW_READ_TIMEOUT_MS = 300_000L;
    public static final String DEFAULT_SLOW_MODEL_KEYWORDS = "reasoner,thinking,o1,o3,r1,deepseek-r";
    /** 端点连续失败达到该次数后触发短期熔断 */
    public static final int DEFAULT_ENDPOINT_FAILURE_THRESHOLD = 3;
    /** 端点熔断冷却时长（毫秒） */
    public static final long DEFAULT_ENDPOINT_COOLDOWN_MS = 30_000L;

    /** 首次失败后的最大重试次数（不含首次请求）；<= 0 表示不重试，上限由执行器钳制为 10 */
    @Value("${WORKAI_AI_RETRY_MAX_RETRIES:${flowengine.workai.gateway.retry.max-retries:2}}")
    private int retryMaxRetries = DEFAULT_RETRY_MAX_RETRIES;

    /** 指数退避初始延迟（毫秒） */
    @Value("${WORKAI_AI_RETRY_INITIAL_BACKOFF_MS:${flowengine.workai.gateway.retry.initial-backoff-ms:500}}")
    private long retryInitialBackoffMs = DEFAULT_RETRY_INITIAL_BACKOFF_MS;

    /** 单次退避上限（毫秒，含抖动后仍不超过该值） */
    @Value("${WORKAI_AI_RETRY_MAX_BACKOFF_MS:${flowengine.workai.gateway.retry.max-backoff-ms:8000}}")
    private long retryMaxBackoffMs = DEFAULT_RETRY_MAX_BACKOFF_MS;

    /** 抖动比例（0~1）：0 为不抖动，0.2 表示在 ±20% 范围内随机 */
    @Value("${WORKAI_AI_RETRY_JITTER_RATIO:${flowengine.workai.gateway.retry.jitter-ratio:0.2}}")
    private double retryJitterRatio = DEFAULT_RETRY_JITTER_RATIO;

    /** 全局最大并发模型调用数（超限立即抛 AI_BUSY，不排队阻塞） */
    @Value("${WORKAI_AI_RATE_LIMIT_MAX_CONCURRENT:${flowengine.workai.gateway.rate-limit.max-concurrent:16}}")
    private int rateLimitMaxConcurrent = DEFAULT_RATE_LIMIT_MAX_CONCURRENT;

    /** 单租户最大并发模型调用数 */
    @Value("${WORKAI_AI_RATE_LIMIT_PER_TENANT_MAX_CONCURRENT:${flowengine.workai.gateway.rate-limit.per-tenant-max-concurrent:4}}")
    private int rateLimitPerTenantMaxConcurrent = DEFAULT_RATE_LIMIT_PER_TENANT_MAX_CONCURRENT;

    /** 全局限速：60 秒滑动窗口内允许的模型调用次数 */
    @Value("${WORKAI_AI_RATE_LIMIT_MAX_REQUESTS_PER_MINUTE:${flowengine.workai.gateway.rate-limit.max-requests-per-minute:120}}")
    private int rateLimitMaxRequestsPerMinute = DEFAULT_RATE_LIMIT_MAX_REQUESTS_PER_MINUTE;

    /** 连接超时（毫秒）：TCP/TLS 建连，不含模型推理时间 */
    @Value("${WORKAI_AI_CONNECT_TIMEOUT_MS:${flowengine.workai.gateway.connect-timeout-ms:10000}}")
    private long connectTimeoutMs = DEFAULT_CONNECT_TIMEOUT_MS;

    /** 普通模型读超时（毫秒）；供应商自身 timeoutSeconds > 0 时优先用供应商值 */
    @Value("${WORKAI_AI_READ_TIMEOUT_MS:${flowengine.workai.gateway.read-timeout-ms:120000}}")
    private long readTimeoutMs = DEFAULT_READ_TIMEOUT_MS;

    /** 慢模型读超时（毫秒），命中 slowModelKeywords 时使用，且不会短于普通读超时 */
    @Value("${WORKAI_AI_SLOW_READ_TIMEOUT_MS:${flowengine.workai.gateway.slow-read-timeout-ms:300000}}")
    private long slowReadTimeoutMs = DEFAULT_SLOW_READ_TIMEOUT_MS;

    /** 慢模型关键字（逗号分隔，按模型名忽略大小写包含匹配） */
    @Value("${WORKAI_AI_SLOW_MODEL_KEYWORDS:${flowengine.workai.gateway.slow-model-keywords:reasoner,thinking,o1,o3,r1,deepseek-r}}")
    private String slowModelKeywords = DEFAULT_SLOW_MODEL_KEYWORDS;

    /** 多端点故障转移：连续失败达到该次数后熔断端点（>=1） */
    @Value("${WORKAI_AI_ENDPOINT_FAILURE_THRESHOLD:${flowengine.workai.gateway.endpoint.failure-threshold:3}}")
    private int endpointFailureThreshold = DEFAULT_ENDPOINT_FAILURE_THRESHOLD;

    /** 多端点故障转移：熔断冷却时长毫秒（>=1000） */
    @Value("${WORKAI_AI_ENDPOINT_COOLDOWN_MS:${flowengine.workai.gateway.endpoint.cooldown-ms:30000}}")
    private long endpointCooldownMs = DEFAULT_ENDPOINT_COOLDOWN_MS;
}
