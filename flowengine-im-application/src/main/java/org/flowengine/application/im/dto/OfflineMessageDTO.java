package org.flowengine.application.im.dto;

import java.time.LocalDateTime;

/**
 * 离线消息DTO
 */
public record OfflineMessageDTO(
    String msgId,
    String userId,
    String content,
    String contentType,
    LocalDateTime createdAt,
    Long expireAt
) {
}
