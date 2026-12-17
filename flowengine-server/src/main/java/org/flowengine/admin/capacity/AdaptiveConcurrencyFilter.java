package org.flowengine.admin.capacity;

import jakarta.annotation.PostConstruct;
import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.PathContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * L1 全局准入过滤器：在鉴权（Sa-Token）之前就以最低成本挡掉过载流量。
 *
 * <p>排在 {@code HIGHEST_PRECEDENCE + 20}：位于演示模式守卫（+10）之后、其余过滤器之前。
 * 准入失败返回 HTTP 429 + {@code Retry-After: 1} + JSON 体，不进入后续任何链路。
 * 放行的请求在同步返回或异步完成（AsyncListener）时归还在途名额并记录耗时与 5xx 样本；
 * 归还用 {@link AtomicBoolean} 保证只执行一次，避免异常/异步路径重复扣减。</p>
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class AdaptiveConcurrencyFilter extends OncePerRequestFilter {

    private static final String BUSY_BODY = "{\"code\":429,\"msg\":\"系统繁忙，请稍后重试\"}";
    private static final String RETRY_AFTER_SECONDS = "1";
    private static final int SERVER_ERROR_STATUS = HttpStatus.INTERNAL_SERVER_ERROR.value();

    private final CapacityProperties props;
    private final AdaptiveCapacityController controller;

    private volatile List<PathPattern> excludePatterns;

    public AdaptiveConcurrencyFilter(CapacityProperties props, AdaptiveCapacityController controller) {
        this.props = props;
        this.controller = controller;
    }

    @PostConstruct
    void initPatterns() {
        // 配置错误的路径表达式在启动期暴露，而不是等到第一个请求才 500
        paths();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (!props.isEnabled() || isExcluded(request)) {
            chain.doFilter(request, response);
            return;
        }
        if (!controller.tryAcquire()) {
            writeBusy(response);
            return;
        }
        Admission admission = new Admission(System.nanoTime());
        try {
            chain.doFilter(request, response);
        } catch (Throwable ex) {
            admission.finish(true);
            throw ex;
        }
        if (request.isAsyncStarted()) {
            try {
                request.getAsyncContext().addListener(new AsyncListener() {
                    @Override
                    public void onComplete(AsyncEvent event) {
                        admission.finish(response.getStatus() >= SERVER_ERROR_STATUS);
                    }

                    @Override
                    public void onTimeout(AsyncEvent event) {
                        admission.finish(true);
                    }

                    @Override
                    public void onError(AsyncEvent event) {
                        admission.finish(true);
                    }

                    @Override
                    public void onStartAsync(AsyncEvent event) {
                        // 异步重新分发不需额外处理
                    }
                });
            } catch (IllegalStateException alreadyCompleted) {
                admission.finish(response.getStatus() >= SERVER_ERROR_STATUS);
            }
        } else {
            admission.finish(response.getStatus() >= SERVER_ERROR_STATUS);
        }
    }

    private boolean isExcluded(HttpServletRequest request) {
        List<PathPattern> patterns = paths();
        if (patterns.isEmpty()) {
            return false;
        }
        String uri = request.getRequestURI();
        String ctx = request.getContextPath();
        String path = (ctx != null && !ctx.isEmpty() && uri != null && uri.startsWith(ctx))
                ? uri.substring(ctx.length()) : uri;
        PathContainer container = PathContainer.parsePath(path == null ? "" : path);
        for (PathPattern pattern : patterns) {
            if (pattern.matches(container)) {
                return true;
            }
        }
        return false;
    }

    private List<PathPattern> paths() {
        List<PathPattern> patterns = excludePatterns;
        if (patterns == null) {
            synchronized (this) {
                patterns = excludePatterns;
                if (patterns == null) {
                    PathPatternParser parser = new PathPatternParser();
                    List<PathPattern> compiled = new ArrayList<>();
                    List<String> configured = props.getExcludePaths();
                    if (configured != null) {
                        for (String p : configured) {
                            if (p != null && !p.isBlank()) {
                                compiled.add(parser.parse(p.trim()));
                            }
                        }
                    }
                    patterns = List.copyOf(compiled);
                    excludePatterns = patterns;
                }
            }
        }
        return patterns;
    }

    private static void writeBusy(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS);
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(BUSY_BODY);
    }

    /** 单次准入的归还句柄：保证 release 恰好执行一次 */
    private final class Admission {
        private final long startNanos;
        private final AtomicBoolean finished = new AtomicBoolean();

        private Admission(long startNanos) {
            this.startNanos = startNanos;
        }

        void finish(boolean error) {
            if (finished.compareAndSet(false, true)) {
                controller.release(System.nanoTime() - startNanos, error);
            }
        }
    }
}