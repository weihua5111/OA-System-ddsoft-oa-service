package org.flowengine.common.websocket.config;

import cn.hutool.core.util.StrUtil;
import org.flowengine.common.satoken.ticket.ConnectionTicketService;
import org.flowengine.common.websocket.config.properties.WebSocketProperties;
import org.flowengine.common.websocket.handler.PlusWebSocketHandler;
import org.flowengine.common.websocket.interceptor.PlusWebSocketInterceptor;
import org.flowengine.common.websocket.listener.WebSocketTopicListener;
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
                                                  WebSocketHandler webSocketHandler, WebSocketProperties webSocketProperties) {
        // 如果WebSocket的路径为空，则设置默认路径为 "/websocket"
        if (StrUtil.isBlank(webSocketProperties.getPath())) {
            webSocketProperties.setPath("/websocket");
        }

        // 20260907-chenweihua-安全说明：WebSocket 允许所有来源
        // 安全风险：WebSocket 连接不受限制，可能存在跨站 WebSocket 劫持风险
        // 缓解措施：
        // 1. WebSocket 端点已通过 PlusWebSocketInterceptor 进行认证保护
        // 2. 只有登录用户才能建立 WebSocket 连接
        // 3. 生产环境应在配置文件中设置具体的允许域名列表
        if (StrUtil.isBlank(webSocketProperties.getAllowedOrigins())) {
            webSocketProperties.setAllowedOrigins("*");
        }

        // 返回一个WebSocketConfigurer对象，用于配置WebSocket
        return registry -> registry
            // 添加WebSocket处理程序和拦截器到指定路径，设置允许的跨域来源
            .addHandler(webSocketHandler, webSocketProperties.getPath())
            .addInterceptors(handshakeInterceptor)
            .setAllowedOrigins(webSocketProperties.getAllowedOrigins());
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
