package org.flowengine.newscollect.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO for creating/updating news solution theme
 */
public record NewsSolutionThemeSaveDTO(
    Long id,
    @NotBlank(message = "Title cannot be blank")
    @Size(max = 255, message = "Title cannot exceed 255 characters")
    String title,
    String introduction,
    String banner,
    String columnDictId
) {}
