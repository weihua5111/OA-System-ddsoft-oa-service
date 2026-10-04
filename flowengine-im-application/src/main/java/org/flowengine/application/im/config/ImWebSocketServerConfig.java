package org.flowengine.application.im.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.web.ImWebSocketHandler;
import org.flowengine.common.satoken.ticket.ConnectionTicketService;
import org.flowengine.infrastructure.im.config.ImRequireTokenPolicy;
import org.flowengine.infrastructure.im.config.ImSaTokenBinder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.HandshakeInterceptor;

import jakarta.annotation.PostConstruct;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * FlowEngine IM 原生 WebSocket 配置（非 STOMP）
 * <p>
 * 端点: /ws-im-native/websocket/{userId}
 * 鉴权: 强制 Sa-Token（Authorization / token）；userId 仅以 token 为准，path/query 只做一致性校验。
 *
 * @author 陈伟华
 */
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ImWebSocketServerConfig implements WebSocketConfigurer {

    private static final Set<String> RESERVED = Set.of(
            "websocket", "ws-im-native", "ws-im", "resource", "dev-api", "api", "fe", "im"
    );

    private final ImWebSocketHandler imWebSocketHandler;

    private final ConnectionTicketService connectionTicketService;

    /** 默认强制 token；仅本地调试可关 */
    @Value("${flowengine.im.websocket.require-token:true}")
    private boolean requireToken;

    /**
     * 允许的 Origin 模式。默认 {@code *} 允许任意域名（跨域由 Token 鉴权兜底）。
     * 如需限制可配逗号分隔列表，例如 {@code https://a.com,https://b.com}。
     */
    @Value("${flowengine.im.websocket.allowed-origin-patterns:*}")
    private String allowedOriginPatterns;

    @Value("${spring.profiles.active:}")
    private String activeProfiles;

    @PostConstruct
    void assertTokenPolicy() {
        ImRequireTokenPolicy.assertSafeOrWarn(requireToken, "WS", activeProfiles, log);
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        HandshakeInterceptor interceptor = new HandshakeInterceptor() {
            @Override
            public boolean beforeHandshake(
                    ServerHttpRequest request,
                    ServerHttpResponse response,
                    WebSocketHandler wsHandler,
                    Map<String, Object> attributes) {
                String claimed = resolveClaimedUserId(request);
                String token = resolveToken(request);

                // 票据优先：URL 上只出现短时效票据，access token 不落进访问日志。
                // 换回的令牌写进会话属性供上行消息绑定登录态，全程不出服务端。
                String ticket = firstQueryValue(request, ConnectionTicketService.PARAM);
                if (ticket != null && !ticket.isBlank()) {
                    String granted = connectionTicketService.resolve(ticket);
                    String userId = granted == null ? null : ImSaTokenBinder.authenticate(granted, claimed);
                    if (userId == null || userId.isBlank()) {
                        log.warn("[IM-WS] 握手拒绝：票据无效或已过期, uri={}", request.getURI());
                        return false;
                    }
                    attributes.put("userId", userId);
                    attributes.put("token", granted);
                    putDeviceAttrs(request, attributes);
                    log.info("[IM-WS] 握手通过(票据): userId={}, deviceId={}", userId, attributes.get("deviceId"));
                    return true;
                }

                if (token != null && !token.isBlank()) {
                    String userId = ImSaTokenBinder.authenticate(token, claimed);
                    if (userId == null || userId.isBlank()) {
                        log.warn("[IM-WS] 握手拒绝：token 鉴权失败, uri={}", request.getURI());
                        return false;
                    }
                    attributes.put("userId", userId);
                    attributes.put("token", token);
                    putDeviceAttrs(request, attributes);
                    log.info("[IM-WS] 握手通过(token): userId={}, deviceId={}",
                            userId, attributes.get("deviceId"));
                    return true;
                }

                if (requireToken) {
                    log.warn("[IM-WS] 握手拒绝：缺少 token, uri={}", request.getURI());
                    return false;
                }

                if (claimed == null || claimed.isBlank()) {
                    log.warn("[IM-WS] 握手拒绝：无 token 且无法解析 userId, uri={}", request.getURI());
                    return false;
                }
                attributes.put("userId", claimed);
                putDeviceAttrs(request, attributes);
                log.warn("[IM-WS] require-token=false，使用明文 userId（勿用于生产）: {}", claimed);
                return true;
            }

            @Override
            public void afterHandshake(
                    ServerHttpRequest request,
                    ServerHttpResponse response,
                    WebSocketHandler wsHandler,
                    Exception exception) {
                // no-op
            }
        };

        String[] origins = allowedOriginPatterns == null || allowedOriginPatterns.isBlank()
                ? new String[]{"*"}
                : allowedOriginPatterns.split("\\s*,\\s*");

        registry.addHandler(imWebSocketHandler, "/ws-im-native/websocket")
                .addInterceptors(interceptor)
                .setAllowedOriginPatterns(origins);

        registry.addHandler(imWebSocketHandler, "/ws-im-native/websocket/{userId}")
                .addInterceptors(interceptor)
                .setAllowedOriginPatterns(origins);

        log.info("[IM-WS] 原生WebSocket端点已注册: /ws-im-native/websocket[/{{userId}}], require-token={}, origins={}",
                requireToken, String.join(",", origins));
    }

    private static String resolveToken(ServerHttpRequest request) {
        String queryToken = firstQueryValue(request, "Authorization", "token", "satoken");
        if (queryToken != null) {
            return stripBearer(queryToken);
        }

        HttpHeaders headers = request.getHeaders();
        String headerAuth = firstHeader(headers, "Authorization", "satoken", "token");
        if (headerAuth != null) {
            return stripBearer(headerAuth);
        }

        if (request instanceof ServletServerHttpRequest servletRequest) {
            var http = servletRequest.getServletRequest();
            String p = http.getParameter("Authorization");
            if (p == null || p.isBlank()) p = http.getParameter("token");
            if (p == null || p.isBlank()) p = http.getParameter("satoken");
            if (p != null && !p.isBlank()) {
                return stripBearer(p);
            }
        }
        return null;
    }

    private static String resolveClaimedUserId(ServerHttpRequest request) {
        String fromQuery = firstQueryValue(request, "userId");
        if (isValidUserId(fromQuery)) {
            return fromQuery.trim();
        }
        String path = request.getURI().getPath();
        if (path != null) {
            String[] parts = path.split("/");
            for (int i = parts.length - 1; i >= 0; i--) {
                if (isValidUserId(parts[i])) {
                    return parts[i].trim();
                }
            }
        }
        return null;
    }

    private static String firstQueryValue(ServerHttpRequest request, String... names) {
        String query = request.getURI().getRawQuery();
        if (query == null || query.isBlank()) {
            query = request.getURI().getQuery();
        }
        if (query == null || query.isBlank()) {
            return null;
        }
        for (String name : names) {
            for (String param : query.split("&")) {
                int eq = param.indexOf('=');
                if (eq <= 0) continue;
                String key = URLDecoder.decode(param.substring(0, eq), StandardCharsets.UTF_8);
                if (!name.equalsIgnoreCase(key)) continue;
                String value = URLDecoder.decode(param.substring(eq + 1), StandardCharsets.UTF_8);
                if (value != null && !value.isBlank()) {
                    return value.trim();
                }
            }
        }
        return null;
    }

    private static String firstHeader(HttpHeaders headers, String... names) {
        if (headers == null) return null;
        for (String name : names) {
            List<String> values = headers.get(name);
            if (values == null || values.isEmpty()) continue;
            String v = values.get(0);
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return null;
    }

    private static String stripBearer(String raw) {
        if (raw == null) return null;
        String t = raw.trim();
        if (t.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return t.substring(7).trim();
        }
        return t;
    }

    private static boolean isValidUserId(String part) {
        if (part == null || part.isBlank()) return false;
        String p = part.trim();
        return !RESERVED.contains(p.toLowerCase());
    }

    private static void putDeviceAttrs(ServerHttpRequest request, Map<String, Object> attributes) {
        String deviceId = firstQueryValue(request, "deviceId", "instanceId");
        if (deviceId == null || deviceId.isBlank()) {
            deviceId = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
        String deviceType = firstQueryValue(request, "deviceType");
        if (deviceType == null || deviceType.isBlank()) {
            deviceType = "WEB";
        }
        attributes.put("deviceId", deviceId.trim());
        attributes.put("instanceId", deviceId.trim());
        attributes.put("deviceType", deviceType.trim().toUpperCase());
    }
}
