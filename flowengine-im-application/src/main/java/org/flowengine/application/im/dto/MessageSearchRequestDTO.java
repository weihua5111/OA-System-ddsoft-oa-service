package org.flowengine.application.im.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * IM消息搜索请求DTO
 */
public record MessageSearchRequestDTO(
    @NotBlank(message = "搜索关键词不能为空")
    @Size(max = 500, message = "搜索关键词长度不能超过500")
    String keyword,

    String sessionId,

    String sessionType,

    List<String> contentTypes,

    String searchType,

    Long startTime,

    Long endTime,

    Integer pageNum,

    Integer pageSize
) {
    public MessageSearchRequestDTO {
        if (pageNum == null || pageNum < 1) pageNum = 1;
        if (pageSize == null || pageSize < 1) pageSize = 20;
        if (pageSize > 100) pageSize = 100;
        if (searchType == null) searchType = "all";
    }
}
