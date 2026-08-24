package org.flowengine.newscollect.application.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO for news collect node response
 */
public record NewsCollectNodeDTO(
    Long id,
    Long parentId,
    Long newsCollectId,
    Integer sort,
    String dirName,
    LocalDateTime createTime,
    LocalDateTime updateTime,
    Integer contentType,
    String newsId,
    List<NewsCollectNodeDTO> children
) {}
