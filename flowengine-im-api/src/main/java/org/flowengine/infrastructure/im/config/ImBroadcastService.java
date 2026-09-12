package org.flowengine.infrastructure.im.config;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.flowengine.infrastructure.im.util.ImRedisKeyScanner;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.data.redis.listener.adapter.MessageListenerAdapter;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * IM消息广播服务（遗留 STOMP 链依赖）
 * <p>
 * 20260912：仅 {@code flowengine.im.legacy-stomp-enabled=true} 时启用。
 *
 * @author 陈伟华
 * @deprecated 使用 {@code ImRealtimePushService}
 */
@Deprecated
@Component
@Slf4j
@ConditionalOnProperty(prefix = "flowengine.im", name = "legacy-stomp-enabled", havingValue = "true")
public class ImBroadcastService {
    private static final Logger logger = LoggerFactory.getLogger(ImBroadcastService.class);

    private volatile RedisMessageListenerContainer listenerContainer;

    @Autowired(required = false)
    public void setListenerContainer(RedisMessageListenerContainer listenerContainer) {
        this.listenerContainer = listenerContainer;
    }

    private final RedisTemplate<String, Object> imRedisTemplate;
    private final ImAsyncMessageService asyncMessageService;

    public ImBroadcastService(RedisTemplate<String, Object> imRedisTemplate, ImAsyncMessageService asyncMessageService) {
        this.imRedisTemplate = imRedisTemplate;
        this.asyncMessageService = asyncMessageService;
    }

    private static final String CHANNEL_PREFIX = "im:channel:";
    private static final String BROADCAST_PREFIX = "im:broadcast:";
    private static final String MEMBER_CHANGE_CHANNEL = "im:channel:member:change:";

    /**
     * 发布消息到频道
     *
     * @param channel 频道名称
     * @param message 消息内容
     */
    public void publish(String channel, Object message) {
        try {
            imRedisTemplate.convertAndSend(CHANNEL_PREFIX + channel, message);
            logger.debug("[IM-Broadcast] 发布消息到频道， channel={}", channel);
        } catch (Exception e) {
            logger.error("[IM-Broadcast] 发布消息到频道失败， channel={}", channel, e);
        }
    }

    /**
     * 广播消息到群组
     *
     * @param groupId 群组ID
     * @param message 消息内容
     */
    public void broadcastToGroup(String groupId, Object message) {
        publish(BROADCAST_PREFIX + groupId, message);
        logger.debug("[IM-Broadcast] 广播消息到群组， groupId={}", groupId);
    }

    /**
     * 广播消息到所有在线用户
     *
     * @param message 消息内容
     */
    public void broadcastToAll(Object message) {
        publish(BROADCAST_PREFIX + "all", message);
        logger.debug("[IM-Broadcast] 广播消息到所有在线用户");
    }

    /**
     * 通知群组成员变更
     *
     * @param groupId 群组ID
     * @param memberId 成员ID
     * @param action 动作类型：add/remove/update
     */
    public void notifyGroupMemberChange(String groupId, String memberId, String action) {
        try {
            String channel = MEMBER_CHANGE_CHANNEL + groupId;
            Object notification = new java.util.HashMap<String, Object>() {{
                put("type", "group_member_change");
                put("groupId", groupId);
                put("memberId", memberId);
                put("action", action);
                put("timestamp", System.currentTimeMillis());
            }};

            imRedisTemplate.convertAndSend(channel, notification);
            logger.info("[IM-Broadcast] 通知群组成员变更， groupId={}, memberId={}, action={}", groupId, memberId, action);
        } catch (Exception e) {
            logger.error("[IM-Broadcast] 通知群组成员变更失败， groupId={}, memberId={}", groupId, memberId, e);
        }
    }

    /**
     * 订阅频道
     *
     * @param channel 频道名称
     * @param listener 消息监听器
     */
    public void subscribe(String channel, MessageListenerAdapter listener) {
        if (listenerContainer == null) {
            logger.warn("[IM-Broadcast] RedisMessageListenerContainer 未配置，跳过订阅 channel={}", channel);
            return;
        }
        try {
            ChannelTopic topic = new ChannelTopic(CHANNEL_PREFIX + channel);
            listenerContainer.addMessageListener(listener, topic);
            logger.debug("[IM-Broadcast] 订阅频道， channel={}", channel);
        } catch (Exception e) {
            logger.error("[IM-Broadcast] 订阅频道失败， channel={}", channel, e);
        }
    }

    /**
     * 取消订阅频道
     *
     * @param channel 频道名称
     * @param listener 消息监听器
     */
    public void unsubscribe(String channel, MessageListenerAdapter listener) {
        if (listenerContainer == null) {
            return;
        }
        try {
            ChannelTopic topic = new ChannelTopic(CHANNEL_PREFIX + channel);
            listenerContainer.removeMessageListener(listener, topic);
            logger.debug("[IM-Broadcast] 取消订阅频道， channel={}", channel);
        } catch (Exception e) {
            logger.error("[IM-Broadcast] 取消订阅频道失败， channel={}", channel, e);
        }
    }

    /**
     * 获取频道订阅者数量
     *
     * @param channel 频道名称
     * @return 订阅者数量
     */
    public long getSubscriberCount(String channel) {
        try {
            String pattern = CHANNEL_PREFIX + channel + ":*";
            Set<String> keys = ImRedisKeyScanner.scan(imRedisTemplate, pattern, 10000);
            return keys.size();
        } catch (Exception e) {
            logger.error("[IM-Broadcast] 获取订阅者数量失败， channel={}", channel, e);
            return 0;
        }
    }

    public long getActiveChannelCount() {
        try {
            String pattern = CHANNEL_PREFIX + "*";
            Set<String> keys = ImRedisKeyScanner.scan(imRedisTemplate, pattern, 10000);
            return keys.size();
        } catch (Exception e) {
            logger.error("[IM-Broadcast] 获取活跃频道数量失败");
            return 0;
        }
    }
}
