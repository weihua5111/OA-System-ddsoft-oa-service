package org.flowengine.im.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * ImAutoReplyExpandSettingUpdateDTO - Auto Reply Expand Setting Update DTO
 *
 * @author ChenWeihua
 */
public record ImAutoReplyExpandSettingUpdateDTO(
    @NotBlank(message = "settingId is required")
    String settingId,

    @Size(max = 100, message = "settingName max 100 chars")
    String settingName,

    String assistantId,

    @Size(max = 200, message = "keyword max 200 chars")
    String keyword,

    String keywordType,

    @Size(max = 4000, message = "replyContent max 4000 chars")
    String replyContent,

    String replyType,

    @Size(max = 500, message = "mediaUrl max 500 chars")
    String mediaUrl,

    Integer priority,

    Integer responseDelay,

    @Size(max = 500, message = "remark max 500 chars")
    String remark
) {}
