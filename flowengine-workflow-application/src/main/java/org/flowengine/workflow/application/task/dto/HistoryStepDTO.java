package org.flowengine.workflow.application.task.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 审批历史步骤DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(description = "审批历史步骤")
public class HistoryStepDTO implements Serializable {

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "步骤Key")
    private String stepKey;

    @Schema(description = "步骤名称")
    private String stepName;

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "用户姓名")
    private String userName;

    @Schema(description = "状态: pending-待处理, completed-已完成")
    private String status;

    @Schema(description = "审批结果: approve-通过, reject-拒绝, back-退回, delegate-转交")
    private String result;

    @Schema(description = "审批意见/备注")
    private String comment;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "处理时长(秒)")
    private Long duration;

    @Schema(description = "时间")
    private LocalDateTime time;
}
