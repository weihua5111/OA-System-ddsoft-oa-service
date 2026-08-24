package org.flowengine.note.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO for creating/updating label
 */
public record NoteLabelSaveDTO(
    Long id,
    @NotBlank(message = "Label name cannot be blank")
    @Size(max = 100, message = "Label name cannot exceed 100 characters")
    String noteLabel,
    String noteLabelType
) {}
