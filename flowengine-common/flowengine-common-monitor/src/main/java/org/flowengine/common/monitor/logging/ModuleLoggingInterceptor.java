package org.flowengine.common.monitor.logging;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.monitor.trace.TraceContext;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

/**
 * FlowEngine 模块日志拦截器
 * <p>
 * 在 HTTP 请求入口自动初始化链路追踪上下文，
 * 并记录请求/响应日志。
 * <p>
 * 配置开关：flowengine.monitor.logging.enabled（默认true）
 *
 * @author 陈伟华
 * @since 2026-04-14
 */
@Component
@Slf4j
public class ModuleLoggingInterceptor implements HandlerInterceptor {

    private static final String TRACE_START_TIME = "traceStartTime";
    private static final String TRACE_ID_HEADER = "X-Trace-Id";
    private static final String SPAN_ID_HEADER = "X-Span-Id";

    private final TraceContext traceContext;

    public ModuleLoggingInterceptor(TraceContext traceContext) {
        this.traceContext = traceContext;
    }

    /**
     * 去除响应头值中的换行符，防御 HTTP 响应头注入（CRLF injection）。
     * 攻击者可借由写入响应头的字段（如链路追踪 ID）注入额外响应头，剔除 \r\n 后消除该风险。
     */
    private static String sanitizeHeaderValue(String value) {
        if (value == null) {
            return null;
        }
        return value.replace("\r", "").replace("\n", "");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        long startTime = System.currentTimeMillis();
        request.setAttribute(TRACE_START_TIME, startTime);

        // 从请求头获取 traceId（如果存在）
        String requestTraceId = request.getHeader(TRACE_ID_HEADER);

        // 初始化链路追踪上下文
        String traceId = traceContext.initContext(requestTraceId);

        // 将 traceId 设置到响应头，方便前端排查
        // 防御 HTTP 响应头注入：traceId 可能回显请求头传入的值，写入前剔除换行符，避免注入额外响应头
        response.setHeader(TRACE_ID_HEADER, sanitizeHeaderValue(traceId));
        response.setHeader(SPAN_ID_HEADER, sanitizeHeaderValue(traceContext.getSpanId()));

        // 记录请求开始日志
        if (log.isDebugEnabled()) {
            log.debug("【HTTP Request】method={}, uri={}, traceId={}, spanId={}",
                    request.getMethod(),
                    request.getRequestURI(),
                    traceId,
                    traceContext.getSpanId());
        }

        return true;
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler, ModelAndView modelAndView) {
        // 可以在这里对响应进行处理
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        Long startTime = (Long) request.getAttribute(TRACE_START_TIME);
        if (startTime == null) {
            startTime = System.currentTimeMillis();
        }
        long duration = System.currentTimeMillis() - startTime;

        String traceId = traceContext.getTraceId();
        String spanId = traceContext.getSpanId();

        if (ex != null) {
            log.error("【HTTP Response】uri={}, status={}, duration={}ms, traceId={}, error={}",
                    request.getRequestURI(),
                    response.getStatus(),
                    duration,
                    traceId != null ? traceId : "-",
                    ex.getMessage());
        } else {
            log.info("【HTTP Response】uri={}, status={}, duration={}ms, traceId={}, spanId={}",
                    request.getRequestURI(),
                    response.getStatus(),
                    duration,
                    traceId != null ? traceId : "-",
                    spanId != null ? spanId : "-");
        }

        // 清理链路追踪上下文
        traceContext.clearContext();
    }
}