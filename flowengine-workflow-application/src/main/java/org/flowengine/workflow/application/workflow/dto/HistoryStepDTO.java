package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 审批历史步骤DTO
 *
 * @author ChenWeihua
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "审批历史步骤")
public class HistoryStepDTO {
    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "步骤Key")
    private String stepKey;

    @Schema(description = "步骤名称")
    private String stepName;

    @Schema(description = "办理人ID")
    private String assigneeId;

    @Schema(description = "办理人姓名")
    private String assigneeName;

    @Schema(description = "状态: completed-已完成, rejected-已拒绝, pending-进行中, current-当前")
    private String status;

    @Schema(description = "审批结果: pass-通过, reject-拒绝")
    private String result;

    @Schema(description = "审批意见")
    private String comment;

    @Schema(description = "开始时间")
    private String startTime;

    @Schema(description = "结束时间")
    private String endTime;

    @Schema(description = "耗时（毫秒）")
    private Long duration;
}
