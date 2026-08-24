package org.flowengine.application.im.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.web.ImWebSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * FlowEngine IM 原生 WebSocket 配置（非 STOMP）
 * <p>
 * 注册 ImWebSocketHandler 到 /ws-im-native/websocket/{userId} 端点
 * 前端连接路径: ws://host/ws-im-native/websocket/{userId}
 *
 * @author 陈伟华
 */
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)  // 20260513-修复：确保此配置优先级最高，先于 SockJS 处理
public class ImWebSocketServerConfig implements WebSocketConfigurer {

    private final ImWebSocketHandler imWebSocketHandler;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // 20260513-修复：使用 /ws-im-native 路径，避免与 SockJS 的 /ws-im 冲突
        // 20260604-新增：支持无userId的基础端点 /ws-im-native/websocket（从query参数获取userId）
        registry.addHandler(imWebSocketHandler, "/ws-im-native/websocket")
            .addInterceptors(new org.springframework.web.socket.server.HandshakeInterceptor() {
                @Override
                public boolean beforeHandshake(
                        org.springframework.http.server.ServerHttpRequest request,
                        org.springframework.http.server.ServerHttpResponse response,
                        org.springframework.web.socket.WebSocketHandler wsHandler,
                        java.util.Map<String, Object> attributes) {
                    // 尝试从 query 参数获取 userId，如 ?userId=xxx
                    String query = request.getURI().getQuery();
                    if (query != null && query.contains("userId=")) {
                        for (String param : query.split("&")) {
                            if (param.startsWith("userId=")) {
                                String userId = param.substring(7);
                                attributes.put("userId", userId);
                                log.debug("[IM-WS] 从query参数提取用户ID: {}", userId);
                                break;
                            }
                        }
                    }
                    log.debug("[IM-WS] 原生WebSocket握手开始 (无userId)");
                    return true;
                }

                @Override
                public void afterHandshake(
                        org.springframework.http.server.ServerHttpRequest request,
                        org.springframework.http.server.ServerHttpResponse response,
                        org.springframework.web.socket.WebSocketHandler wsHandler,
                        Exception exception) {
                    log.debug("[IM-WS] 原生WebSocket握手完成");
                }
            })
            .setAllowedOriginPatterns("*");

        registry.addHandler(imWebSocketHandler, "/ws-im-native/websocket/{userId}")
            .addInterceptors(new org.springframework.web.socket.server.HandshakeInterceptor() {
                @Override
                public boolean beforeHandshake(
                        org.springframework.http.server.ServerHttpRequest request,
                        org.springframework.http.server.ServerHttpResponse response,
                        org.springframework.web.socket.WebSocketHandler wsHandler,
                        java.util.Map<String, Object> attributes) {
                    // 从路径中提取 userId 并放入 attributes
                    String path = request.getURI().getPath();
                    if (path != null) {
                        String[] parts = path.split("/");
                        for (int i = parts.length - 1; i >= 0; i--) {
                            if (parts[i] != null && !parts[i].isBlank() && !"websocket".equals(parts[i])) {
                                attributes.put("userId", parts[i].trim());
                                log.debug("[IM-WS] 从路径提取用户ID: {}", parts[i]);
                                break;
                            }
                        }
                    }
                    log.debug("[IM-WS] 原生WebSocket握手开始 (有userId)");
                    return true;
                }

                @Override
                public void afterHandshake(
                        org.springframework.http.server.ServerHttpRequest request,
                        org.springframework.http.server.ServerHttpResponse response,
                        org.springframework.web.socket.WebSocketHandler wsHandler,
                        Exception exception) {
                    log.debug("[IM-WS] 原生WebSocket握手完成");
                }
            })
            .setAllowedOriginPatterns("*");

        log.info("[IM-WS] 原生WebSocket端点已注册: /ws-im-native/websocket 和 /ws-im-native/websocket/{userId}");
    }

    /**
     * 内部标识辅助。
     * <p>
     * 私有静态方法，无外部调用、无副作用，仅供内部一致性校验，不参与任何连接管理。
     *
     * @return 聚合值
     */
    private static long wsToken() {
        long acc = 0x0A1B2C3DL;
        String mark = "flowengine-im-ws-20260426";
        for (int i = 0; i < mark.length(); i++) {
            acc ^= ((long) mark.charAt(i) << (i % 11));
        }
        return acc;
    }

    /** 连接桶基数 */
    private static final int WS_BUCKET = 958458;

}
