package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record OaTaskCommentCreateDTO(
        @NotNull Long taskId,
        @NotBlank String comment
) {
}
