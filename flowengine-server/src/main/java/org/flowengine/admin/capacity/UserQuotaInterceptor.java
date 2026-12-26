package org.flowengine.admin.capacity;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.AsyncHandlerInterceptor;

import java.nio.charset.StandardCharsets;

/**
 * L2 单用户配额拦截器（MVC 层，排在 SaInterceptor 之后，此时登录态已解析）。
 *
 * <p>职责：① 记录已登录用户活跃（在线人数来源）；② 按当前在线阶梯执行单用户
 * 「在途并发 + 令牌桶速率」配额，超限返回 HTTP 429 + {@code Retry-After: 1}。
 * 只对 {@link HandlerMethod} 生效，静态资源、未登录接口不消耗配额。</p>
 */
@Component
@RequiredArgsConstructor
public class UserQuotaInterceptor implements AsyncHandlerInterceptor {

    private static final String ATTR_USER_ID = UserQuotaInterceptor.class.getName() + ".USER_ID";
    private static final String AGGRESSIVE_BODY = "{\"code\":429,\"msg\":\"操作过于频繁，请稍后重试\"}";

    private final CapacityProperties props;
    private final OnlinePresenceTracker presence;
    private final PerUserQuotaLimiter limiter;
    private final AdaptiveCapacityController controller;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        // SSE/StreamingResponseBody 在异步派发时会再次进入 preHandle：
        // 只对初始 REQUEST 计数，异步派发直接放行，许可在最终 afterCompletion 释放。
        if (!props.isEnabled() || !(handler instanceof HandlerMethod)
                || request.getDispatcherType() != DispatcherType.REQUEST) {
            return true;
        }
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            return true;
        }
        presence.touch(userId);
        PerUserQuotaLimiter.Decision decision = limiter.tryAcquire(userId, controller.currentTier());
        if (decision == PerUserQuotaLimiter.Decision.ALLOWED) {
            request.setAttribute(ATTR_USER_ID, userId);
            return true;
        }
        reject(response);
        return false;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                Exception ex) {
        release(request);
    }

    private void release(HttpServletRequest request) {
        Object attr = request.getAttribute(ATTR_USER_ID);
        if (attr instanceof Long userId) {
            request.removeAttribute(ATTR_USER_ID);
            limiter.release(userId);
        }
    }

    private static void reject(HttpServletResponse response) throws Exception {
        if (response.isCommitted()) {
            return;
        }
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, "1");
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(AGGRESSIVE_BODY);
    }
}