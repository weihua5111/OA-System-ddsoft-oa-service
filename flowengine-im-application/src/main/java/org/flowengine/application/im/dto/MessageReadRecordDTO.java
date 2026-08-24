package org.flowengine.application.im.dto;

import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-新增：消息阅读记录DTO
 */
public record MessageReadRecordDTO(
    String id,
    String msgId,
    String userId,
    String userName,
    String userAvatar,
    LocalDateTime readTime
) {
}
