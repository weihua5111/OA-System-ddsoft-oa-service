package org.flowengine.application.im.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 20260401-陈伟华-新增：更新小助理命令
 */
@Schema(description = "更新小助理命令")
public record UpdateAssistantCommand(
    @Schema(description = "小助理ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "ID不能为空")
    String id,

    String name,
    Integer backgroundImageType,
    String backgroundImage,
    String backgroundColour,
    String leftBubbleColour,
    String leftBubbleCharacters,
    String rightBubbleColour,
    String rightBubbleCharacters,
    String logoImageAddress,
    String robotImageAddress,
    String receptionList,
    String help,
    String selectedApp,
    String selectedAppName,
    String originMarking,
    String isOpenColumn,
    String columnId,
    String isHistory,
    String isNoLogin
) {}
