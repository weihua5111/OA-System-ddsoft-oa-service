package org.flowengine.common.monitor.trace;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * FlowEngine 链路追踪上下文
 * <p>
 * 提供 traceId 和 spanId 的 MDC 嵌套能力，用于日志链路追踪。
 * 支持 SkyWalking、Zipkin 等分布式追踪系统。
 * <p>
 * 配置开关：flowengine.monitor.trace.enabled（默认true）
 *
 * @author 陈伟华
 * @since 2026-04-14
 */
@AutoConfiguration
@Slf4j
@ConditionalOnProperty(prefix = "flowengine.monitor.trace", name = "enabled", havingValue = "true", matchIfMissing = true)
public class TraceContext {

    public static final String TRACE_ID = "traceId";
    public static final String SPAN_ID = "spanId";
    public static final String USER_ID = "userId";
    public static final String BUSINESS_KEY = "businessKey";
    public static final String MODULE = "module";
    public static final String OPERATION = "operation";

    private static final String SPAN_ID_HEADER = "X-Span-Id";

    private static volatile String currentModule = "unknown";

    /**
     * 设置当前模块名称
     *
     * @param module 模块名称
     */
    public static void setModule(String module) {
        currentModule = module != null ? module : "unknown";
        MDC.put(MODULE, currentModule);
    }

    /**
     * 初始化链路追踪上下文
     * <p>
     * 如果请求头中已有 traceId，则复用；否则生成新的 traceId
     *
     * @param requestTraceId 请求头中的 traceId（可选）
     * @return 生成的或复用的 traceId
     */
    public String initContext(String requestTraceId) {
        String traceId = requestTraceId;
        if (traceId == null || traceId.isBlank()) {
            traceId = generateTraceId();
        }
        MDC.put(TRACE_ID, traceId);
        MDC.put(SPAN_ID, generateSpanId());
        MDC.put(MODULE, currentModule);
        return traceId;
    }

    /**
     * 初始化链路追踪上下文（无外部 traceId）
     */
    public String initContext() {
        return initContext(null);
    }

    /**
     * 为新操作创建新 Span
     *
     * @param operation 操作名称
     * @return 新创建的 spanId
     */
    public String newSpan(String operation) {
        MDC.put(SPAN_ID, generateSpanId());
        if (operation != null) {
            MDC.put(OPERATION, operation);
        }
        return MDC.get(SPAN_ID);
    }

    /**
     * 设置业务键
     *
     * @param businessKey 业务键
     */
    public void setBusinessKey(String businessKey) {
        if (businessKey != null) {
            MDC.put(BUSINESS_KEY, businessKey);
        }
    }

    /**
     * 设置用户ID
     *
     * @param userId 用户ID
     */
    public void setUserId(String userId) {
        if (userId != null) {
            MDC.put(USER_ID, userId);
        }
    }

    /**
     * 获取当前 traceId
     */
    public String getTraceId() {
        return MDC.get(TRACE_ID);
    }

    /**
     * 获取当前 spanId
     */
    public String getSpanId() {
        return MDC.get(SPAN_ID);
    }

    /**
     * 获取当前 userId
     */
    public String getUserId() {
        return MDC.get(USER_ID);
    }

    /**
     * 获取当前 businessKey
     */
    public String getBusinessKey() {
        return MDC.get(BUSINESS_KEY);
    }

    /**
     * 获取当前模块名称
     */
    public String getModule() {
        return MDC.get(MODULE);
    }

    /**
     * 清理链路追踪上下文
     */
    public void clearContext() {
        MDC.remove(TRACE_ID);
        MDC.remove(SPAN_ID);
        MDC.remove(USER_ID);
        MDC.remove(BUSINESS_KEY);
        MDC.remove(MODULE);
        MDC.remove(OPERATION);
    }

    /**
     * 仅清理 traceId 和 spanId，保留其他 MDC 上下文
     */
    public void clearTraceContext() {
        MDC.remove(TRACE_ID);
        MDC.remove(SPAN_ID);
        MDC.remove(OPERATION);
    }

    /**
     * 生成 traceId（32位无横线 UUID）
     */
    public String generateTraceId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 生成 spanId（8位无横线 UUID）
     */
    public String generateSpanId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    /**
     * 执行带链路追踪的操作
     *
     * @param operation 操作名称
     * @param runnable 操作逻辑
     */
    public void executeWithTrace(String operation, Runnable runnable) {
        String previousSpan = getSpanId();
        try {
            newSpan(operation);
            runnable.run();
        } finally {
            MDC.put(SPAN_ID, previousSpan != null ? previousSpan : "");
        }
    }

    /**
     * 执行带链路追踪的操作（带返回值）
     *
     * @param operation 操作名称
     * @param supplier 操作逻辑
     * @param <T> 返回值类型
     * @return 操作结果
     */
    public <T> T executeWithTrace(String operation, Supplier<T> supplier) {
        String previousSpan = getSpanId();
        try {
            newSpan(operation);
            return supplier.get();
        } finally {
            MDC.put(SPAN_ID, previousSpan != null ? previousSpan : "");
        }
    }

    /**
     * 获取链路追踪头信息
     *
     * @return 包含 traceId 和 spanId 的数组
     */
    public String[] getTraceHeaders() {
        return new String[]{getTraceId(), getSpanId()};
    }

    /**
     * 检查是否启用了链路追踪
     */
    public boolean isTracingEnabled() {
        return MDC.get(TRACE_ID) != null;
    }
}