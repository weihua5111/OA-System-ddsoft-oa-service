package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 已办任务DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "已办任务DTO")
public class DoneTaskDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "任务ID")
    private String taskId;

    @Schema(description = "任务名称")
    private String taskName;

    @Schema(description = "流程名称")
    private String processName;

    @Schema(description = "发起人")
    private String initiator;

    @Schema(description = "办理时间")
    private String doneTime;

    @Schema(description = "当前步骤")
    private String currentStep;

    @Schema(description = "审批意见")
    private String opinion;

    @Schema(description = "办理结果: agree-同意, reject-拒绝, transfer-转交, back-退回")
    private String result;

    @Schema(description = "流程实例ID")
    private String instanceId;

    @Schema(description = "表单ID")
    private String formId;

    @Schema(description = "任务Key")
    private String taskKey;

    @Schema(description = "发起时间")
    private String startTime;

    @Schema(description = "完成时间")
    private String endTime;

    @Schema(description = "总耗时")
    private String totalTime;
}
