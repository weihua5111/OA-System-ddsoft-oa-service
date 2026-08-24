package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 抄送我的任务DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "抄送我的任务DTO")
public class CcTaskDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "抄送记录ID")
    private String ccId;

    @Schema(description = "任务名称")
    private String taskName;

    @Schema(description = "流程名称")
    private String processName;

    @Schema(description = "发起人")
    private String initiator;

    @Schema(description = "抄送时间")
    private String ccTime;

    @Schema(description = "当前步骤")
    private String currentStep;

    @Schema(description = "是否已读: false-未读, true-已读")
    private Boolean readStatus;

    @Schema(description = "流程实例ID")
    private String instanceId;

    @Schema(description = "表单ID")
    private String formId;

    @Schema(description = "任务ID")
    private String taskId;

    @Schema(description = "发起时间")
    private String startTime;

    @Schema(description = "抄送人")
    private String ccBy;

    @Schema(description = "备注")
    private String remark;
}
