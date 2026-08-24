package org.flowengine.infrastructure.im.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * FlowEngine IM WebSocket 配置（STOMP 模式）
 * 注意：ruoyi-common-websocket 已注册websocket 端点（原生WebSocket）
 * 此配置额外注册 ws-im 端点（STOMP over WebSocket）供 LayIM 前端使用
 *
 * 20260406-阙文锶-新增：添加连接事件监控和指标上报
 *
 * @author ChenWeihua
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
@Slf4j
public class ImWebSocketConfig implements WebSocketMessageBrokerConfigurer {

    /** WebSocket 指标服务 */
    private final ImWebSocketMetrics webSocketMetrics;

    @Override
    public void configureMessageBroker(org.springframework.messaging.simp.config.MessageBrokerRegistry config) {
        config.enableSimpleBroker("/queue", "/topic");
        config.setApplicationDestinationPrefixes("/app");
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws-im")
            .setAllowedOriginPatterns("*")
            .withSockJS()
            .setInterceptors(new org.springframework.web.socket.server.HandshakeInterceptor() {
                @Override
                public boolean beforeHandshake(org.springframework.http.server.ServerHttpRequest request,
                                               org.springframework.http.server.ServerHttpResponse response,
                                               org.springframework.web.socket.WebSocketHandler wsHandler,
                                               @org.springframework.lang.Nullable java.util.Map<String, Object> attributes) {
                    log.debug("[IM-WebSocket] STOMP WebSocket 握手开始");
                    return true;
                }

                @Override
                public void afterHandshake(org.springframework.http.server.ServerHttpRequest request,
                                           org.springframework.http.server.ServerHttpResponse response,
                                           org.springframework.web.socket.WebSocketHandler wsHandler,
                                           @org.springframework.lang.Nullable Exception exception) {
                    log.debug("[IM-WebSocket] STOMP WebSocket 握手完成");
                }
            });

        registry.addEndpoint("/ws-im")
            .setAllowedOriginPatterns("*");

        log.info("[IM-WebSocket] IM STOMP WebSocket 端点已注册: /ws-im");
    }

    /**
     * 记录 WebSocket 连接成功
     */
    public void onConnectionSuccess(String sessionId) {
        webSocketMetrics.onWebSocketConnectionSuccess();
        log.debug("[IM-WebSocket] WebSocket 连接成功，sessionId: {}，活跃连接数: {}",
            sessionId, webSocketMetrics.getActiveWebSocketConnections());
    }

    /**
     * 记录 WebSocket 连接失败
     */
    public void onConnectionFailed(String sessionId, Throwable cause) {
        webSocketMetrics.onWebSocketConnectionFailed(cause.getMessage());
        log.warn("[IM-WebSocket] WebSocket 连接失败，sessionId: {}，原因: {}", sessionId, cause.getMessage());
    }

    /**
     * 记录 WebSocket 连接关闭
     */
    public void onConnectionClosed(String sessionId) {
        webSocketMetrics.onWebSocketConnectionClosed();
        log.debug("[IM-WebSocket] WebSocket 连接关闭，sessionId: {}，活跃连接数: {}",
            sessionId, webSocketMetrics.getActiveWebSocketConnections());
    }

    /**
     * 记录 WebSocket 消息推送
     */
    public void onMessagePushed(String userId, boolean success, long startTime) {
        webSocketMetrics.recordPush(userId, success, startTime);
    }
}
