package org.flowengine.im.application.dto;

import java.time.LocalDateTime;

/**
 * WelcomeLogDTO - Welcome Message Log Response DTO
 *
 * @author 陈伟华
 */
public record WelcomeLogDTO(
    Long logId,
    String welcomeId,
    Long userId,
    Long toUserId,
    String groupId,
    String sessionId,
    String welcomeContent,
    LocalDateTime sendTime,
    Boolean isRead,
    LocalDateTime readTime,
    LocalDateTime createTime
) {}
