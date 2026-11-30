package org.flowengine.application.im.dto;

import java.time.LocalDateTime;

/**
 * 新增：小助理设置DTO
 *
 */
public record AssistantDTO(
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
    String columnName,
    String isHistory,
    String isNoLogin,
    String virtuallyUserId,
    String photo,
    String createBy,
    LocalDateTime createTime,
    Integer delFlag
) {}
