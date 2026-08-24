package org.flowengine.application.im.dto;

/**
 * IM消息搜索结果DTO
 */
public record MessageSearchResultDTO(
    String msgId,
    String sessionId,
    String sessionType,
    String fromId,
    String fromName,
    String toUserId,
    String toUserName,
    String groupId,
    String groupName,
    String content,
    String contentType,
    Long timestamp,
    String highlightedContent,
    String attachmentUrl,
    String attachmentName
) {}
