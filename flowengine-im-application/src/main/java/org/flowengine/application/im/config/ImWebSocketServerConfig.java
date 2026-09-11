package org.flowengine.application.im.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.web.ImWebSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

/**
 * FlowEngine IM 原生 WebSocket 配置（非 STOMP）
 * <p>
 * 注册 ImWebSocketHandler 到 /ws-im-native/websocket/{userId} 端点
 * 前端连接路径: ws://host/ws-im-native/websocket/{userId}?userId=...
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

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        HandshakeInterceptor interceptor = new HandshakeInterceptor() {
            @Override
            public boolean beforeHandshake(
                    ServerHttpRequest request,
                    ServerHttpResponse response,
                    WebSocketHandler wsHandler,
                    Map<String, Object> attributes) {
                String userId = resolveUserId(request);
                if (userId == null || userId.isBlank()) {
                    log.warn("[IM-WS] 握手拒绝：无法解析 userId, uri={}", request.getURI());
                    return false;
                }
                attributes.put("userId", userId);
                log.info("[IM-WS] 握手通过: userId={}", userId);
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

        registry.addHandler(imWebSocketHandler, "/ws-im-native/websocket")
                .addInterceptors(interceptor)
                .setAllowedOriginPatterns("*");

        registry.addHandler(imWebSocketHandler, "/ws-im-native/websocket/{userId}")
                .addInterceptors(interceptor)
                .setAllowedOriginPatterns("*");

        log.info("[IM-WS] 原生WebSocket端点已注册: /ws-im-native/websocket 和 /ws-im-native/websocket/{userId}");
    }

    private static String resolveUserId(ServerHttpRequest request) {
        // 1) query ?userId=
        String query = request.getURI().getQuery();
        if (query != null && query.contains("userId=")) {
            for (String param : query.split("&")) {
                if (param.startsWith("userId=")) {
                    String uid = URLDecoder.decode(param.substring(7), StandardCharsets.UTF_8);
                    if (isValidUserId(uid)) return uid.trim();
                }
            }
        }
        // 2) path /ws-im-native/websocket/{userId}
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

    private static boolean isValidUserId(String part) {
        if (part == null || part.isBlank()) return false;
        String p = part.trim();
        return !RESERVED.contains(p.toLowerCase());
    }
}
