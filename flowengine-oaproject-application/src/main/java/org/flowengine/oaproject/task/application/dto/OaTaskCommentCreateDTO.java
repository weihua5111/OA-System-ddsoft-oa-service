package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record OaTaskCommentCreateDTO(
        @NotNull Long taskId,
        @NotBlank String comment,
        /** @提及的用户 ID 列表（P1-03：落 at_users 并触发通知） */
        List<Long> atUsers
) {
}
