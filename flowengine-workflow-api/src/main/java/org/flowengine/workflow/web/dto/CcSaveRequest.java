package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 抄送保存请求DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(name = "CcSaveRequest", description = "抄送保存请求")
public record CcSaveRequest(
        @Schema(description = "流程实例ID")
        @NotNull(message = "实例ID不能为空")
        String instId,

        @Schema(description = "当前用户ID")
        String userId,

        @Schema(description = "被抄送人ID列表")
        @NotEmpty(message = "被抄送人不能为空")
        List<String> ccUserIds,

        @Schema(description = "步骤ID")
        String stepId,

        @Schema(description = "步骤名称")
        String stepName,

        @Schema(description = "任务ID")
        String taskId,

        @Schema(description = "抄送意见")
        String opinion
) {}
