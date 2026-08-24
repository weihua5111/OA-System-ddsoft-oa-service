package org.flowengine.newscollect.application.dto;

import java.time.LocalDateTime;

/**
 * DTO for news solution response
 */
public record NewsSolutionDTO(
    Long id,
    String title,
    Integer isTop,
    Integer isStat,
    String columnDictId,
    String typeDictId,
    String backImg,
    String coverImg,
    String topImg,
    String introduction,
    LocalDateTime createTime,
    LocalDateTime updateTime
) {}
