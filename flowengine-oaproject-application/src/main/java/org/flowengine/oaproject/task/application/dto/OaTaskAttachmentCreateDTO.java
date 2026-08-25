package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.NotNull;

public record OaTaskAttachmentCreateDTO(
        @NotNull Long taskId,
        String fileName,
        String fileUrl
) {
}
