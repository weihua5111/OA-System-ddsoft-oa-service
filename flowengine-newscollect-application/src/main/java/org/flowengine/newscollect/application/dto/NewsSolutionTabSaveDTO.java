package org.flowengine.newscollect.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO for creating/updating news solution tab
 */
public record NewsSolutionTabSaveDTO(
    Long id,
    @NotBlank(message = "Tab name cannot be blank")
    @Size(max = 255, message = "Tab name cannot exceed 255 characters")
    String tabName,
    String newsList,
    String newsCollects,
    Long parentId,
    Long newsSolutionId,
    Integer sort
) {}
