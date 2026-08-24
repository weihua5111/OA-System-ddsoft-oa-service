package org.flowengine.im.dto;

import java.time.LocalDateTime;

/**
 * ImAutoReplyExpandSettingDTO - Auto Reply Expand Setting Response DTO
 *
 * @author ChenWeihua
 */
public record ImAutoReplyExpandSettingDTO(
    String settingId,
    String settingName,
    String assistantId,
    String keyword,
    String keywordType,
    String replyContent,
    String replyType,
    String mediaUrl,
    Integer priority,
    Integer matchCount,
    Boolean isEnabled,
    Boolean isSystem,
    Integer responseDelay,
    String createBy,
    LocalDateTime createTime,
    String updateBy,
    LocalDateTime updateTime,
    String delFlag,
    String remark
) {}
