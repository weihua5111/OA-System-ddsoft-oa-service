package org.flowengine.newscollect.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO for creating/updating news solution
 */
public record NewsSolutionSaveDTO(
    Long id,
    @NotBlank(message = "Title cannot be blank")
    @Size(max = 255, message = "Title cannot exceed 255 characters")
    String title,
    Integer isTop,
    Integer isStat,
    String columnDictId,
    String typeDictId,
    String backImg,
    String coverImg,
    String topImg,
    String introduction
) {}
