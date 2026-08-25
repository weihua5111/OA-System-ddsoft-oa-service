package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 任务验收创建入参（B-P1-01）
 *
 * @param taskId        任务ID
 * @param mode          验收方式 single/counter/level
 * @param requiredCount 需通过人数（会签/逐级），默认 1
 * @param acceptanceItems 验收项清单（可空）
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskAcceptanceCreateDTO(
        @NotNull Long taskId,
        @NotBlank String mode,
        @Min(1) @Max(50) Integer requiredCount,
        List<String> acceptanceItems
) {
}