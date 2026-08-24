package org.flowengine.note.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO for creating/updating note
 */
public record NoteSaveDTO(
    Long id,
    @NotBlank(message = "Title cannot be blank")
    @Size(max = 255, message = "Title cannot exceed 255 characters")
    String noteTitle,
    String noteContent,
    String noteDirectory,
    String noteLabel,
    String noteLabelType,
    Long noteParentId,
    String noteSort,
    String noteShareUser
) {}
