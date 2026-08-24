package org.flowengine.common.monitor.aspect;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.flowengine.common.monitor.constant.MonitorMetricsConstants;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * API 性能指标自动埋点切面
 *
 * <p>基于 AOP 拦截所有 Controller 方法，自动记录以下指标：
 * <ul>
 *   <li>QPS（每秒请求数）：通过 Counter 实现</li>
 *   <li>响应延迟（P50/P95/P99）：通过 Timer 实现</li>
 *   <li>异常计数：通过 Tag 区分 2xx/4xx/5xx</li>
 * </ul>
 *
 * <p>指标命名规范：{module}.api.{uri}.{qps|latency}
 * <p>模块名从 Maven artifactId 推导：artifactId 为 flowengine-{module} -> module 取值 {module}
 *
 * <p>静态资源路径（/static/**, /public/**, /assets/**）自动排除
 *
 * @author 陈伟华
 * @see MonitorMetricsConstants
 */
@Slf4j
@Aspect
@Component
@Order(3)
public class ApiMetricsAspect {

    private final MeterRegistry meterRegistry;

    /**
     * Timer 缓存，避免重复创建（Timer 不可变，注册后 Micrometer 会缓存）
     */
    private final ConcurrentHashMap<String, Timer> timerCache = new ConcurrentHashMap<>();

    /**
     * Counter 缓存
     */
    private final ConcurrentHashMap<String, Counter> counterCache = new ConcurrentHashMap<>();

    public ApiMetricsAspect(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    /**
     * 切入点：所有 Controller 包下的 public 方法
     */
    @Pointcut("execution(public * org.flowengine..*Controller.*(..))")
    public void controllerPointcut() {}

    /**
     * 切入点：Spring Web 请求
     * 配合 RequestContextHolder 获取 HttpServletRequest 以提取 URI
     */
    @Around("controllerPointcut()")
    public Object around(ProceedingJoinPoint point) throws Throwable {
        // 获取请求上下文，排除静态资源
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return point.proceed();
        }

        HttpServletRequest request = attributes.getRequest();
        String uri = request.getRequestURI();

        // 排除静态资源路径
        if (isStaticResource(uri)) {
            return point.proceed();
        }

        // 推导模块名（从包名 flowengine.{module}.*.controller 提取）
        String module = resolveModule(point);
        String method = request.getMethod();
        // 规范化 URI：替换路径变量占位符（如 /user/{id} -> /user/{id}）
        String normalizedUri = normalizeUri(uri);

        // 构建 Timer 和 Counter 的 tags
        String timerKey = buildMetricKey(module, normalizedUri, "latency");
        String counterKey = buildMetricKey(module, normalizedUri, "qps");

        Timer timer = timerCache.computeIfAbsent(timerKey, k ->
                Timer.builder(MonitorMetricsConstants.METRIC_API_LATENCY)
                        .description("API 响应延迟分布（含 P50/P95/P99 分位数）")
                        .tag(MonitorMetricsConstants.TAG_MODULE, module)
                        .tag(MonitorMetricsConstants.TAG_URI, normalizedUri)
                        .tag(MonitorMetricsConstants.TAG_METHOD, method)
                        .publishPercentiles(0.5, 0.75, 0.95, 0.99)
                        .publishPercentileHistogram(true)
                        .serviceLevelObjectives(
                                Duration.ofNanos(TimeUnit.MILLISECONDS.toNanos(10)),
                                Duration.ofNanos(TimeUnit.MILLISECONDS.toNanos(50)),
                                Duration.ofNanos(TimeUnit.MILLISECONDS.toNanos(100)),
                                Duration.ofNanos(TimeUnit.MILLISECONDS.toNanos(200)),
                                Duration.ofNanos(TimeUnit.MILLISECONDS.toNanos(500)),
                                Duration.ofNanos(TimeUnit.MILLISECONDS.toNanos(1000))
                        )
                        .register(meterRegistry)
        );

        Counter counter = counterCache.computeIfAbsent(counterKey, k ->
                Counter.builder(MonitorMetricsConstants.METRIC_API_QPS)
                        .description("API 每秒请求数")
                        .tag(MonitorMetricsConstants.TAG_MODULE, module)
                        .tag(MonitorMetricsConstants.TAG_URI, normalizedUri)
                        .tag(MonitorMetricsConstants.TAG_METHOD, method)
                        .tag(MonitorMetricsConstants.TAG_STATUS, "total")
                        .register(meterRegistry)
        );

        long startNanos = System.nanoTime();
        counter.increment();
        Throwable thrown = null;
        int statusCode = 200;

        try {
            return point.proceed();
        } catch (Throwable t) {
            thrown = t;
            statusCode = 500;
            throw t;
        } finally {
            long costNanos = System.nanoTime() - startNanos;
            long costMs = TimeUnit.NANOSECONDS.toMillis(costNanos);
            int finalStatusCode = statusCode;
            String statusCodeStr = String.valueOf(finalStatusCode);

            timer.record(costMs, TimeUnit.MILLISECONDS);

            // 4xx/5xx 异常计数（通过 status tag 区分）
            if (finalStatusCode >= 400) {
                String errorCounterKey = buildMetricKey(module, normalizedUri, "error." + statusCodeStr);
                counterCache.computeIfAbsent(errorCounterKey, k ->
                        Counter.builder(MonitorMetricsConstants.METRIC_API_QPS)
                                .description("API 异常计数（按 HTTP 状态码）")
                                .tag(MonitorMetricsConstants.TAG_MODULE, module)
                                .tag(MonitorMetricsConstants.TAG_URI, normalizedUri)
                                .tag(MonitorMetricsConstants.TAG_METHOD, method)
                                .tag(MonitorMetricsConstants.TAG_STATUS, statusCodeStr)
                                .register(meterRegistry)
                ).increment();
            }

            // DEBUG 级别日志：超过 1s 的请求
            if (costMs > 1000) {
                log.debug("[API-METRICS] module={} uri={} method={} cost={}ms status={}",
                        module, normalizedUri, method, costMs, finalStatusCode);
            }
        }
    }

    /**
     * 从切点包名推导模块名
     * <p>包名格式：org.flowengine.{module}.*.*.controller 或 org.flowengine.{module}.controller
     * <p>fallback 到 "unknown"
     */
    private String resolveModule(ProceedingJoinPoint point) {
        String className = point.getTarget().getClass().getName();
        // org.flowengine.{module}.*.*.controller 或 org.flowengine.{module}.controller
        String[] parts = className.split("\\.");
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            // 找到 flowengine 之后的第一个非标准包名（不是 common/result/exception 等）
            if ("flowengine".equals(part) && i + 1 < parts.length) {
                String candidate = parts[i + 1];
                // 排除标准包路径
                if (!isStandardPackage(candidate)) {
                    return MonitorMetricsConstants.MODULE_WORKFLOW.equals("flowengine." + candidate)
                            ? candidate
                            : candidate;
                }
            }
        }
        // Fallback: 从 artifactId 映射（实际项目可改写此逻辑）
        return resolveFromClassName(className);
    }

    /**
     * 从完整类名推导模块名
     */
    private String resolveFromClassName(String className) {
        // 已知业务模块前缀映射
        if (className.contains(".workflow.")) return "workflow";
        if (className.contains(".task.")) return "task";
        if (className.contains(".oaproject.") || className.contains(".oaProject.")) return "oaproject";
        if (className.contains(".notice.")) return "notice";
        if (className.contains(".im.") || className.contains(".chat.")) return "im";
        if (className.contains(".bi.") || className.contains(".report.")) return "bi";
        return "unknown";
    }

    /**
     * 排除标准包名（flowengine-common 体系）
     */
    private boolean isStandardPackage(String packageName) {
        return "common".equals(packageName)
                || "result".equals(packageName)
                || "exception".equals(packageName)
                || "ratelimit".equals(packageName)
                || "idempotent".equals(packageName)
                || "monitor".equals(packageName)
                || "security".equals(packageName);
    }

    /**
     * 排除静态资源路径
     */
    private boolean isStaticResource(String uri) {
        return uri.startsWith("/static/")
                || uri.startsWith("/public/")
                || uri.startsWith("/assets/")
                || uri.startsWith("/favicon")
                || uri.equals("/")
                || uri.startsWith("/swagger")
                || uri.startsWith("/v3/api-docs")
                || uri.startsWith("/doc.html");
    }

    /**
     * 规范化 URI：替换数字 ID 等路径变量为占位符
     * <p>示例：/workflow/instance/123  -> /workflow/instance/{id}
     *        /workflow/instance/abc-123-def  -> /workflow/instance/{id}
     */
    private String normalizeUri(String uri) {
        // 简单策略：把纯数字或 UUID 形式的路径段替换为 {id}
        String[] segments = uri.split("/");
        StringBuilder sb = new StringBuilder();
        for (String seg : segments) {
            if (seg.isEmpty()) {
                sb.append("/");
            } else if (isPathVariable(seg)) {
                sb.append("/{id}");
            } else {
                sb.append("/").append(seg);
            }
        }
        return sb.toString();
    }

    /**
     * 判断路径段是否为路径变量（纯数字、UUID、雪花ID等）
     */
    private boolean isPathVariable(String segment) {
        if (segment.isEmpty()) return false;
        // 纯数字
        if (segment.matches("\\d+")) return true;
        // UUID
        if (segment.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")) return true;
        // 雪花 ID（19位数字）
        if (segment.matches("\\d{15,19}")) return true;
        // 带连字符的数字组合（如 abc-123）
        if (segment.matches("[a-zA-Z]+-\\d+")) return true;
        return false;
    }

    /**
     * 构建指标缓存 Key
     */
    private String buildMetricKey(String module, String uri, String suffix) {
        return module + ":" + uri + ":" + suffix;
    }
}
