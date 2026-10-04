package org.flowengine.common.sse.config;

import org.flowengine.common.satoken.ticket.ConnectionTicketService;
import org.flowengine.common.sse.controller.SseController;
import org.flowengine.common.sse.core.SseEmitterManager;
import org.flowengine.common.sse.listener.SseTopicListener;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * SSE 自动装配
 *
 * @author 陈伟华
 */
@AutoConfiguration
@ConditionalOnProperty(value = "sse.enabled", havingValue = "true")
@EnableConfigurationProperties(SseProperties.class)
public class SseAutoConfiguration {

    @Bean
    public SseEmitterManager sseEmitterManager() {
        return new SseEmitterManager();
    }

    @Bean
    public SseTopicListener sseTopicListener() {
        return new SseTopicListener();
    }

    @Bean
    public SseController sseController(SseEmitterManager sseEmitterManager,
                                       ConnectionTicketService connectionTicketService) {
        return new SseController(sseEmitterManager, connectionTicketService);
    }

}
