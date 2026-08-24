package org.flowengine.application.im.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 20260401-陈伟华-新增：创建小助理命令
 */
@Schema(description = "创建小助理命令")
public record CreateAssistantCommand(
    @Schema(description = "小助理名称", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "名称不能为空")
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
