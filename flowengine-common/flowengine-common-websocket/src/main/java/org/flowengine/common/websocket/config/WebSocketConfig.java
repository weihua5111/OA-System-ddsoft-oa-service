package org.flowengine.common.websocket.config;

import cn.hutool.core.util.StrUtil;
import org.flowengine.common.satoken.ticket.ConnectionTicketService;
import org.flowengine.common.websocket.config.properties.WebSocketProperties;
import org.flowengine.common.websocket.handler.PlusWebSocketHandler;
import org.flowengine.common.websocket.interceptor.PlusWebSocketInterceptor;
import org.flowengine.common.websocket.listener.WebSocketTopicListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Arrays;

/**
 * WebSocket 配置
 *
 * @author zendwang
 */
@AutoConfiguration
@ConditionalOnProperty(value = "websocket.enabled", havingValue = "true")
@EnableConfigurationProperties(WebSocketProperties.class)
@EnableWebSocket
@EnableScheduling
public class WebSocketConfig {

    @Bean
    public WebSocketConfigurer webSocketConfigurer(HandshakeInterceptor handshakeInterceptor,
                                                  WebSocketHandler webSocketHandler, WebSocketProperties webSocketProperties,
                                                  @Value("${flowengine.cors.allowed-origins:}") String corsAllowedOrigins) {
        // 如果WebSocket的路径为空，则设置默认路径为 "/websocket"
        if (StrUtil.isBlank(webSocketProperties.getPath())) {
            webSocketProperties.setPath("/websocket");
        }

        // 专项来源未配置时沿用 HTTP 侧白名单，避免两处跨域口径不一致。
        // 两者都为空时不注册任何允许来源（Spring 仅放行同源），不再回落通配 "*"。
        String raw = StrUtil.isBlank(webSocketProperties.getAllowedOrigins())
            ? corsAllowedOrigins : webSocketProperties.getAllowedOrigins();
        String[] origins = raw == null ? new String[0] : Arrays.stream(raw.split(","))
            .map(String::trim)
            .filter(StrUtil::isNotBlank)
            .toArray(String[]::new);

        // 返回一个WebSocketConfigurer对象，用于配置WebSocket
        return registry -> registry
            // 添加WebSocket处理程序和拦截器到指定路径，设置允许的跨域来源
            .addHandler(webSocketHandler, webSocketProperties.getPath())
            .addInterceptors(handshakeInterceptor)
            .setAllowedOriginPatterns(origins);
    }

    @Bean
    public HandshakeInterceptor handshakeInterceptor(WebSocketProperties webSocketProperties,
                                                    ConnectionTicketService connectionTicketService) {
        return new PlusWebSocketInterceptor(webSocketProperties, connectionTicketService);
    }

    @Bean
    public WebSocketHandler webSocketHandler(ApplicationEventPublisher eventPublisher) {
        PlusWebSocketHandler handler = new PlusWebSocketHandler();
        handler.setEventPublisher(eventPublisher);
        return handler;
    }

    @Bean
    public WebSocketTopicListener topicListener() {
        return new WebSocketTopicListener();
    }
}
