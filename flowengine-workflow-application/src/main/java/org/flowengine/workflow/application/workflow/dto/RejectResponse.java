package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

/**
 * 退回响应DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(description = "退回响应")
public record RejectResponse(
    @Schema(description = "是否成功")
    boolean success,

    @Schema(description = "退回类型")
    String backType,

    @Schema(description = "来源步骤ID")
    String fromStepId,

    @Schema(description = "来源步骤名称")
    String fromStepName,

    @Schema(description = "目标步骤ID")
    String toStepId,

    @Schema(description = "目标步骤名称")
    String toStepName,

    @Schema(description = "目标用户ID")
    String toUserId,

    @Schema(description = "目标用户名称")
    String toUserName,

    @Schema(description = "退回时间")
    LocalDateTime backTime,

    @Schema(description = "消息")
    String message
) {}
