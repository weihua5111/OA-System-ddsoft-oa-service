package org.flowengine.application.im.dto;

import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-新增：系统消息DTO
 *
 * @author ChenWeihua
 */
public record SysMessageDTO(
    String msgId,
    String userId,
    String toUserId,
    Integer titleId,
    String title,
    String content,
    String contentUrl,
    String contentType,
    LocalDateTime timestamp,
    boolean read,
    boolean received
) {
}
