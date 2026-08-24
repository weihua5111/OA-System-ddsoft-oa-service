package org.flowengine.newscollect.application.dto;

import java.time.LocalDateTime;

/**
 * DTO for news solution theme response
 */
public record NewsSolutionThemeDTO(
    Long id,
    String title,
    String introduction,
    String banner,
    String columnDictId,
    LocalDateTime createTime,
    LocalDateTime updateTime
) {}
