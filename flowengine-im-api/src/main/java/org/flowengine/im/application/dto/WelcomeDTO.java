package org.flowengine.im.application.dto;

import java.time.LocalDateTime;

/**
 * WelcomeDTO - Welcome Message Response DTO
 *
 * @author 陈伟华
 */
public record WelcomeDTO(
    String welcomeId,
    String welcomeName,
    String welcomeType,
    String triggerType,
    String welcomeContent,
    String welcomePicture,
    String welcomeAudio,
    Boolean isEnabled,
    Integer priority,
    String createBy,
    LocalDateTime createTime,
    String updateBy,
    LocalDateTime updateTime,
    String remark
) {}
