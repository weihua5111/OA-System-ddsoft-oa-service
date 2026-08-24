package org.flowengine.workflow.application.workflow.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

/**
 * 可退回步骤VO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(description = "可退回步骤VO")
public record BackableStepVO(
    @Schema(description = "步骤ID")
    String stepId,

    @Schema(description = "步骤名称")
    String stepName,

    @Schema(description = "审批人ID")
    String userId,

    @Schema(description = "审批人姓名")
    String userName,

    @Schema(description = "审批时间")
    LocalDateTime approveTime,

    @Schema(description = "步骤顺序")
    Integer stepOrder
) {}
