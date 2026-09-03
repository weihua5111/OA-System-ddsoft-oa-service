package org.flowengine.system.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.system.controller.monitor.RedisWebSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * Redis WebSocket CLI 配置
 * <p>
 * 注册 /ws-redis/cli 端点，提供 Redis 命令交互终端
 *
 * @author 陈伟华
 */
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RedisWebSocketConfig implements WebSocketConfigurer {

    private final RedisWebSocketHandler redisWebSocketHandler;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(redisWebSocketHandler, "/ws-redis/cli")
            .addInterceptors(new org.springframework.web.socket.server.HandshakeInterceptor() {
                @Override
                public boolean beforeHandshake(
                        org.springframework.http.server.ServerHttpRequest request,
                        org.springframework.http.server.ServerHttpResponse response,
                        org.springframework.web.socket.WebSocketHandler wsHandler,
                        java.util.Map<String, Object> attributes) {
                    log.debug("[Redis-WS] WebSocket 握手开始");
                    return true;
                }

                @Override
                public void afterHandshake(
                        org.springframework.http.server.ServerHttpRequest request,
                        org.springframework.http.server.ServerHttpResponse response,
                        org.springframework.web.socket.WebSocketHandler wsHandler,
                        Exception exception) {
                    log.debug("[Redis-WS] WebSocket 握手完成");
                }
            })
            .setAllowedOriginPatterns("*");

        log.info("[Redis-WS] Redis WebSocket CLI 端点已注册: /ws-redis/cli");
    }
}
