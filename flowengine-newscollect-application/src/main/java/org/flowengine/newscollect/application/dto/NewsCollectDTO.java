package org.flowengine.newscollect.application.dto;

import java.time.LocalDateTime;

/**
 * DTO for news collect response
 */
public record NewsCollectDTO(
    Long id,
    String name,
    String columnDictId,
    String typeDictId,
    String columnDictName,
    String typeDictName,
    String coverImg,
    Integer sort,
    String tagDictId,
    Long createBy,
    LocalDateTime createTime,
    Long updateBy,
    LocalDateTime updateTime,
    String nameColour,
    String fontSize,
    Integer display,
    String description
) {}
