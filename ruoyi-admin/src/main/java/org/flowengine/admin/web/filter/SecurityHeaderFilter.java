package org.flowengine.admin.web.filter;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 20260513-修复：安全响应头过滤器
 * <p>
 * 为所有响应添加安全相关的响应头，特别是允许 WebSocket 连接：
 * - Content-Security-Policy: connect-src * ws: wss:
 * - Access-Control-Allow-Origin: *
 * <p>
 * 解决前端 WebSocket 连接被 CSP 阻止的问题
 *
 * @author 陈伟华
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@Slf4j
public class SecurityHeaderFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        String path = httpRequest.getRequestURI();

        // 为 WebSocket 路径和 SSE 路径添加特殊 CSP 头
        if (path.contains("/ws-") || path.contains("/sse") || path.contains("/websocket")) {
            // 允许所有 WebSocket 连接
            httpResponse.setHeader("Content-Security-Policy",
                "default-src 'none'; connect-src * ws: wss:; script-src 'self'; style-src 'self' 'unsafe-inline'");
            httpResponse.setHeader("Access-Control-Allow-Origin", "*");
            httpResponse.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
            httpResponse.setHeader("Access-Control-Allow-Headers", "*");
            httpResponse.setHeader("Access-Control-Allow-Credentials", "true");
        }

        // 继续处理请求
        chain.doFilter(request, response);
    }
}
