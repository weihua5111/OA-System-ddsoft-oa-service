package org.flowengine.newscollect.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO for creating/updating news collect
 */
public record NewsCollectSaveDTO(
    Long id,
    @NotBlank(message = "Name cannot be blank")
    @Size(max = 255, message = "Name cannot exceed 255 characters")
    String name,
    String columnDictId,
    String typeDictId,
    String columnDictName,
    String typeDictName,
    String coverImg,
    Integer sort,
    String tagDictId,
    String nameColour,
    String fontSize,
    Integer display,
    String description
) {}
