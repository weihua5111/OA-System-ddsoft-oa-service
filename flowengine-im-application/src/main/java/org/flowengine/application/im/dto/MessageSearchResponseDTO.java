package org.flowengine.application.im.dto;

import java.util.List;

/**
 * IM消息搜索响应DTO
 */
public record MessageSearchResponseDTO(
    String keyword,
    String searchType,
    long totalCount,
    int currentCount,
    int totalPages,
    int pageNum,
    int pageSize,
    List<MessageSearchResultDTO> results,
    long searchDuration,
    List<String> suggestions
) {}
