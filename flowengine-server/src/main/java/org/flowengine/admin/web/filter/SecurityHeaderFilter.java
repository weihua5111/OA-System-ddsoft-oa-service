package org.flowengine.admin.web.filter;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.flowengine.common.core.security.CorsOriginUtils;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Set;

/**
 * 20260513-修复：安全响应头过滤器
 * <p>
 * 为所有响应添加安全相关的响应头，特别是允许 WebSocket 连接：
 * - Content-Security-Policy: connect-src * ws: wss:
 * - Access-Control-Allow-Origin: 白名单回显（2026-09-26 加固，见下）
 * <p>
 * 解决前端 WebSocket 连接被 CSP 阻止的问题
 *
 * <p>2026-09-26 安全加固（Semgrep CORS_ANY_ORIGIN 类规则）：原实现恒为
 * {@code Access-Control-Allow-Origin: *} 且与 {@code Allow-Credentials: true} 组合，
 * 等于向任意来源开放携带凭证的跨域读写（CSRF/数据泄露面）。现改为按
 * {@code flowengine.cors.allowed-origins} 白名单（与 CorsSecurityConfig 同一配置）回显请求
 * Origin，白名单外来源不再获得跨域授权；同源请求（无 Origin 头）行为不受影响。
 *
 * @author 陈伟华
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@Slf4j
public class SecurityHeaderFilter implements Filter {

    /**
     * CORS 允许来源白名单，与 CorsSecurityConfig 共用同一配置项，逗号分隔。
     */
    @Value("${flowengine.cors.allowed-origins:}")
    private String allowedOriginsConfig;

    /** 解析后的白名单，启动时算一次，避免每个请求都切分字符串。 */
    private Set<String> allowedOrigins;

    /**
     * 白名单为空时 {@link CorsOriginUtils#resolve} 恒返回 null，本过滤器不会下发任何跨域授权，
     * 即「留空 = 关闭全部跨域授权」（同源请求不带 Origin 头，不受影响），与 CorsSecurityConfig、
     * CryptoFilter、ResourcesConfig 口径一致。此处只告警，提示部署方显式枚举来源域名。
     */
    @jakarta.annotation.PostConstruct
    public void initAllowedOrigins() {
        this.allowedOrigins = CorsOriginUtils.parse(allowedOriginsConfig);
        if (this.allowedOrigins.isEmpty()) {
            log.warn("[安全告警] flowengine.cors.allowed-origins 未配置，WebSocket/SSE 跨域授权已全部关闭"
                + "（同源不受影响）；生产环境必须显式枚举前端来源域名。");
        }
    }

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
            // 安全加固（Semgrep CORS_ANY_ORIGIN）：仅当请求 Origin 在白名单内才回显 Origin，
            // 禁止 * 与 Allow-Credentials 组合；白名单外来源与无 Origin 的同源请求均不设跨域授权。
            String origin = CorsOriginUtils.resolve(allowedOrigins, httpRequest.getHeader("Origin"));
            if (origin != null) {
                httpResponse.setHeader("Access-Control-Allow-Origin", origin);
                httpResponse.setHeader("Vary", "Origin");
                httpResponse.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
                httpResponse.setHeader("Access-Control-Allow-Headers", "*");
                httpResponse.setHeader("Access-Control-Allow-Credentials", "true");
            }
        }

        // 继续处理请求
        chain.doFilter(request, response);
    }

}
