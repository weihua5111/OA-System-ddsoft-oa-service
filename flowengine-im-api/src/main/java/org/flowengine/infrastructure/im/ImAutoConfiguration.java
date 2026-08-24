package org.flowengine.infrastructure.im;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.flowengine.infrastructure.im.aspect.ImIdempotentAspect;
import org.flowengine.infrastructure.im.config.*;
import org.flowengine.infrastructure.im.repository.ImAutoReplyExpandSettingRepositoryImpl;
import org.flowengine.infrastructure.im.repository.ImAttentionRepositoryImpl;
import org.flowengine.infrastructure.im.repository.ImAutoReplyRepositoryImpl;
import org.flowengine.infrastructure.im.repository.ImAssistantRepositoryImpl;
import org.flowengine.infrastructure.im.repository.ImCalendarRepositoryImpl;
import org.flowengine.infrastructure.im.repository.ImMailRepositoryImpl;
import org.flowengine.infrastructure.im.repository.ImMailboxRepositoryImpl;
import org.flowengine.infrastructure.im.repository.ImMailComposeRepositoryImpl;
import org.flowengine.infrastructure.im.repository.ImSysMessageRepositoryImpl;
import org.flowengine.infrastructure.im.service.ImIdempotentService;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;

/**
 * FlowEngine IM 模块自动配置类
 * <p>
 * 自动配置内容：
 * - WebSocket和SSE长连接配置
 * - Redis缓存和消息队列配置
 * - 多级缓存、异步消息、消息撤回等核心服务
 *
 * @author ChenWeihua
 * @note JDK 25 + Lombok proc=full 支持简化Logger
 */
@AutoConfiguration
@EnableConfigurationProperties(ImProperties.class)
@Import({
    ImWebSocketConfig.class,
    ImThreadPoolConfig.class,
    ImRedisConfig.class,
    ImCacheConfiguration.class,
    ImVirtualThreadConfig.class,
    ImAsyncMessageService.class,
    ImMessageRecallService.class,
    ImEmojiService.class,
    ImReadReceiptCacheService.class,
    ImAutoReplyService.class,
    ImAutoReplyExpandSettingRepositoryImpl.class,
    ImBroadcastService.class,
    ImSecurityUtil.class,
    ImIdempotentService.class,
    ImIdempotentAspect.class,
    ImAttentionRepositoryImpl.class,
    ImSysMessageRepositoryImpl.class,
    ImAutoReplyRepositoryImpl.class,
    ImAssistantRepositoryImpl.class,
    ImCalendarRepositoryImpl.class,
    ImMailRepositoryImpl.class,
    ImMailboxRepositoryImpl.class,
    ImMailComposeRepositoryImpl.class
})
@ConditionalOnProperty(prefix = "flowengine.im", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ImAutoConfiguration {

    private static final Logger log = LoggerFactory.getLogger(ImAutoConfiguration.class);

    public ImAutoConfiguration() {
        log.info("FlowEngine IM 模块自动配置已加载，所有组件已成功注册到Spring容器中");
    }
}
