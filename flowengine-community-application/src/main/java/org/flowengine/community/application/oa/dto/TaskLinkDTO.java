package org.flowengine.community.application.oa.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 任务关联DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record TaskLinkDTO(
    @NotBlank(message = "任务ID不能为空")
    String taskId,
    String taskTitle,
    String stageId
) {
}
