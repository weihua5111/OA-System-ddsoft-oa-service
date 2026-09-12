package org.flowengine.infrastructure.im.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * FlowEngine IM WebSocket 配置（STOMP 模式）
 * 注意：ruoyi-common-websocket 已注册websocket 端点（原生WebSocket）
 * 此配置额外注册 ws-im 端点（STOMP over WebSocket）供 LayIM 前端使用
 *
 * P2-14: 已通过特性开关控制，默认关闭（前端已迁移到原生WebSocket /ws-im-native）
 * 配置项: im.legacy-stomp-enabled
 *
 * 20260406-阙文锶-新增：添加连接事件监控和指标上报
 *
 * @author ChenWeihua
 */
@Configuration
@EnableWebSocketMessageBroker
@ConditionalOnProperty(name = "im.legacy-stomp-enabled", havingValue = "true")
@Slf4j
public class ImWebSocketConfig implements WebSocketMessageBrokerConfigurer {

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
}
