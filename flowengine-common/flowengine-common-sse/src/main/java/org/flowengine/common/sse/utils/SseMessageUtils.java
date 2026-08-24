package org.flowengine.common.sse.utils;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.sse.dto.SseMessageDto;

/**
 * SSE消息工具类
 *
 * @author 陈伟华
 */
@Slf4j
public class SseMessageUtils {

    private SseMessageUtils() {
    }

    /**
     * 发布SSE消息
     *
     * @param messageDto 消息对象
     */
    public static void publishMessage(SseMessageDto messageDto) {
        if (messageDto == null) {
            return;
        }
        try {
            // TODO: 实现SSE消息发布逻辑
            // 可以通过 Spring ApplicationEventPublisher 或 Redis Pub/Sub 实现
            log.debug("发布SSE消息: message={}, userIds={}, type={}",
                messageDto.getMessage(), messageDto.getUserIds(), messageDto.getType());
        } catch (Exception e) {
            log.error("发布SSE消息失败: {}", e.getMessage());
        }
    }

    /**
     * 向指定用户发送消息
     *
     * @param userId  用户ID
     * @param message 消息内容
     */
    public static void sendToUser(Long userId, String message) {
        SseMessageDto dto = new SseMessageDto();
        dto.setMessage(message);
        dto.setUserIds(java.util.Collections.singletonList(userId));
        publishMessage(dto);
    }

    /**
     * 向多个用户发送消息
     *
     * @param userIds 用户ID列表
     * @param message 消息内容
     */
    public static void sendToUsers(java.util.List<Long> userIds, String message) {
        SseMessageDto dto = new SseMessageDto();
        dto.setMessage(message);
        dto.setUserIds(userIds);
        publishMessage(dto);
    }

    /**
     * 广播消息给所有用户
     *
     * @param message 消息内容
     */
    public static void broadcast(String message) {
        SseMessageDto dto = new SseMessageDto();
        dto.setMessage(message);
        dto.setUserIds(null); // null表示所有用户
        publishMessage(dto);
    }
}
