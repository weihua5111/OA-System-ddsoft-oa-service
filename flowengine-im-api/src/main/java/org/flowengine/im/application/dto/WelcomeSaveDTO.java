package org.flowengine.im.application.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * WelcomeSaveDTO - Welcome Message Save DTO
 *
 * @author 陈伟华
 */
public record WelcomeSaveDTO(
    String welcomeId,

    @NotBlank(message = "welcomeName is required")
    String welcomeName,

    @NotBlank(message = "welcomeType is required")
    String welcomeType,

    @NotBlank(message = "triggerType is required")
    String triggerType,

    @NotBlank(message = "welcomeContent is required")
    String welcomeContent,

    String welcomePicture,

    String welcomeAudio,

    Boolean isEnabled,

    Integer priority,

    String remark
) {}
