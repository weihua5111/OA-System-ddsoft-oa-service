package org.flowengine.common.monitor.slow;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.monitor.trace.TraceContext;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.async.CallableProcessingInterceptor;
import org.springframework.web.context.request.async.WebAsyncUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.AsyncHandlerInterceptor;

import java.util.concurrent.Callable;

/**
 * 慢接口采集拦截器（MVC 层）。
 *
 * <p>：放在 MVC 拦截器而非 Servlet Filter，是为了两件事：
 * <ol>
 *   <li>此时鉴权链已跑完，<b>能拿到登录人</b>（filter 外层拿不到，satoken 此时可能还没解析 token）；</li>
 *   <li>afterCompletion 早于 satoken 清理上下文，<b>归属人不会丢</b>。</li>
 * </ol>
 *
 * <p><b>异步请求</b>（DeferredResult / Callable / SSE）：请求线程在 preHandle 之后就会退出，
 * 若只把上下文放在 ThreadLocal 里，Tomcat 线程被下一条请求复用时会发生"SQL 轨迹串台"。
 * 因此：Holder 同时挂到 request attribute（跨线程可见），
 * {@link #afterConcurrentHandlingStarted} 在请求线程上清 ThreadLocal，
 * 异步完成时的 afterCompletion 从 attribute 取回 Holder 继续判定。
 *
 * <p>判定口径：总耗时 ≥ requestThreshold 或存在单条 SQL ≥ sqlThreshold 才落库；
 * 落库内容包含 SQL 条数、SQL 总耗时、最慢语句与一句话根因。
 */
@Slf4j
public class SlowRequestInterceptor implements AsyncHandlerInterceptor {

    /** 本次请求是否由本拦截器开启了采集 */
    private static final String ATTR_OPENED = "SLOW_LOG_CONTEXT_OPENED";
    /** 采集上下文：异步线程也能拿到 */
    private static final String ATTR_HOLDER = "SLOW_LOG_CONTEXT_HOLDER";

    private final SlowLogProperties properties;
    private final SlowLogWriter writer;
    private final TraceContext traceContext;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public SlowRequestInterceptor(SlowLogProperties properties, SlowLogWriter writer, TraceContext traceContext) {
        this.properties = properties;
        this.writer = writer;
        this.traceContext = traceContext;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!properties.isEnabled() || isExcluded(request.getRequestURI())) {
            return true;
        }
        SlowLogContext.open(request.getRequestURI(), request.getMethod(), resolveClientIp(request),
                resolveTraceId(request), currentUserId(), currentUsername(), System.nanoTime());
        SlowLogContext.Holder holder = SlowLogContext.peek();
        request.setAttribute(ATTR_OPENED, Boolean.TRUE);
        request.setAttribute(ATTR_HOLDER, holder);
        registerAsyncAttribution(request, holder);
        return true;
    }

    /**
     * 20261219-chenweihua：让 MVC 异步（返回 Callable 的 Controller）里执行的 SQL 归属到本请求。
     *
     * <p>必须在这里注册而不是 {@code afterConcurrentHandlingStarted}：后者在异步任务已经提交之后才回调，
     * 那时再挂拦截器来不及。{@code CallableProcessingInterceptor.preProcess} 在异步线程上、
     * 任务执行前调用，正好用来把 Holder 挂到那条线程；postProcess / afterCompletion 再摘掉，
     * 避免线程池复用串台。
     *
     * <p>Spring 7 的 {@code WebAsyncManager} 已移除 {@code setTaskDecorator}，这是当前唯一可用的挂点。
     * DeferredResult 由业务自己的线程完成，没有统一挂点，需业务侧用 {@code SlowLogContext.wrap} 显式归属。
     */
    private void registerAsyncAttribution(HttpServletRequest request, SlowLogContext.Holder holder) {
        if (holder == null) {
            return;
        }
        try {
            WebAsyncUtils.getAsyncManager(request)
                    .registerCallableInterceptor(ATTR_HOLDER, new HolderAdoptingInterceptor(holder));
        } catch (Exception e) {
            // 归属只是观测增强，挂不上不能影响请求
            log.debug("[慢接口] 注册异步归属拦截器失败: {}", e.getMessage());
        }
    }

    /** 20261219-chenweihua：把请求的 Holder 带到 Callable 执行线程，结束后摘掉。 */
    private static final class HolderAdoptingInterceptor implements CallableProcessingInterceptor {

        private final SlowLogContext.Holder holder;

        private HolderAdoptingInterceptor(SlowLogContext.Holder holder) {
            this.holder = holder;
        }

        @Override
        public <T> void preProcess(NativeWebRequest request, Callable<T> task) {
            SlowLogContext.adopt(holder);
        }

        @Override
        public <T> void postProcess(NativeWebRequest request, Callable<T> task, Object concurrentResult) {
            SlowLogContext.close();
        }

        @Override
        public <T> void afterCompletion(NativeWebRequest request, Callable<T> task) {
            SlowLogContext.close();
        }
    }

    /** 异步请求：请求线程即将归还线程池，清掉 ThreadLocal（Holder 已挂在 request 上不会丢） */
    @Override
    public void afterConcurrentHandlingStarted(HttpServletRequest request, HttpServletResponse response, Object handler) {
        SlowLogContext.close();
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        if (!Boolean.TRUE.equals(request.getAttribute(ATTR_OPENED))) {
            return;
        }
        try {
            SlowLogContext.Holder holder = (SlowLogContext.Holder) request.getAttribute(ATTR_HOLDER);
            if (holder == null) {
                holder = SlowLogContext.peek();
            }
            if (holder == null) {
                return;
            }
            long totalMs = holder.totalMs();
            long slowestMs = holder.slowest() == null ? 0 : holder.slowest().durationMs();
            if (totalMs >= properties.getRequestThresholdMs() || slowestMs >= properties.getSqlThresholdMs()) {
                SlowLogRecord record = SlowLogBuilder.fromRequest(holder, resolveHandlerName(handler),
                        response.getStatus(), properties);
                writer.enqueue(record);
                log.info("[慢接口] {} {} 耗时 {}ms（SQL {}ms/{} 条，最慢 {}ms）traceId={} 结论：{}",
                        holder.httpMethod(), holder.uri(), totalMs, holder.sqlTotalMs(), holder.sqlCount(),
                        slowestMs, holder.traceId(), record.getRootCause());
            }
        } catch (Exception e) {
            // 采集失败不能影响响应（响应此时已提交，抛出去只会污染日志）
            log.debug("[慢接口] 采集异常: {}", e.getMessage());
        } finally {
            SlowLogContext.close();
        }
    }

    private boolean isExcluded(String uri) {
        for (String pattern : properties.getExcludePaths()) {
            if (pathMatcher.match(pattern, uri)) {
                return true;
            }
        }
        return false;
    }

    private String resolveHandlerName(Object handler) {
        if (handler instanceof HandlerMethod handlerMethod) {
            return handlerMethod.getBeanType().getSimpleName() + "." + handlerMethod.getMethod().getName();
        }
        return handler == null ? null : handler.getClass().getSimpleName();
    }

    /**
     * 优先用前端随请求带来的 X-Trace-Id：客户端超时上报用的就是同一个 ID，
     * 这样「浏览器等了 10s 的记录」与「后端实际处理这条请求的记录」能直接对上。
     * MDC 里的 ID 作为兜底（拦截器顺序变化时仍可用）。
     */
    private String resolveTraceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        if (header != null && !header.isBlank()) {
            String safe = header.replaceAll("[^a-zA-Z0-9-]", "");
            if (!safe.isEmpty()) {
                return safe.length() > 64 ? safe.substring(0, 64) : safe;
            }
        }
        try {
            return traceContext == null ? null : traceContext.getTraceId();
        } catch (Exception e) {
            return null;
        }
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            return comma > 0 ? forwarded.substring(0, comma).trim() : forwarded.trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }

    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    private String currentUsername() {
        try {
            String nick = LoginHelper.getNickName();
            if (nick != null && !nick.isBlank()) {
                return nick;
            }
            return LoginHelper.getUsername();
        } catch (Exception e) {
            return null;
        }
    }
}
