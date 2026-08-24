package org.flowengine.application.im.dto;

import java.time.LocalDateTime;

/**
 * IM监控会话DTO
 */
public record MonitoringSessionDTO(
    String id,
    String monitorUserId,
    String monitoredUserId,
    String monitoredUserName,
    String monitoredUserAvatar,
    String type,
    LocalDateTime lastChatTime,
    int unread,
    boolean top,
    boolean notDisturb
) {
    /**
     * 获取最后消息时间（兼容方法）
     */
    public LocalDateTime getLastMessageTime() {
        return lastChatTime;
    }

    /**
     * 最后消息时间（兼容record方法的命名）
     */
    public LocalDateTime lastMessageTime() {
        return lastChatTime;
    }
}
