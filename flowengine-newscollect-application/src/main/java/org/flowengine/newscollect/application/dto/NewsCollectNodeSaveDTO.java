package org.flowengine.newscollect.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO for creating/updating news collect node
 */
public record NewsCollectNodeSaveDTO(
    Long id,
    Long newsCollectId,
    Long parentId,
    @NotBlank(message = "Directory name cannot be blank")
    @Size(max = 255, message = "Directory name cannot exceed 255 characters")
    String dirName,
    Integer contentType,
    Integer sort,
    String newsId
) {}
