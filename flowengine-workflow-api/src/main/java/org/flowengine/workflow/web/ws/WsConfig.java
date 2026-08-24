package org.flowengine.workflow.web.ws;

import org.flowengine.workflow.web.ws.ConfigChangeWsHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * v3.0 WS 配置 —— 注册 {@link ConfigChangeWsHandler} 并订阅所有 Redis config:* 频道
 *
 * @author weihua
 * @since 2026-08-05
 */
@Configuration
@EnableWebSocket
public class WsConfig implements WebSocketConfigurer {

    private final ConfigChangeWsHandler configChangeWsHandler;

    public WsConfig(ConfigChangeWsHandler configChangeWsHandler) {
        this.configChangeWsHandler = configChangeWsHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(configChangeWsHandler, "/ws/config")
            .setAllowedOriginPatterns("*");
    }

    /**
     * 订阅所有 {@code config:*} 频道（用 pattern subscribe 而非固定频道）
     */
    @Bean
    public RedisMessageListenerContainer redisMessageListenerContainer(RedisConnectionFactory factory) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(factory);
        container.addMessageListener(configChangeWsHandler, new PatternTopic("config:*"));
        return container;
    }
}