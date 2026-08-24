package org.flowengine.im.dto;

/**
 * ImAutoReplyExpandSettingMatchDTO - Auto Reply Expand Setting Match Result DTO
 *
 * @author ChenWeihua
 */
public record ImAutoReplyExpandSettingMatchDTO(
    boolean matched,
    String settingId,
    String settingName,
    String keyword,
    String keywordType,
    String replyContent,
    String replyType,
    String mediaUrl,
    Integer responseDelay
) {}
