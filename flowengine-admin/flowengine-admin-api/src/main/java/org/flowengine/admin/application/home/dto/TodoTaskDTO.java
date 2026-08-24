package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 待办任务DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "待办任务DTO")
public class TodoTaskDTO implements Serializable {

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

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "当前步骤")
    private String currentStep;

    @Schema(description = "紧急程度: urgent-紧急, normal-一般, timeout-超时")
    private String urgency;

    @Schema(description = "截止时间")
    private String dueTime;

    @Schema(description = "流程实例ID")
    private String instanceId;

    @Schema(description = "表单ID")
    private String formId;

    @Schema(description = "任务Key")
    private String taskKey;

    @Schema(description = "摘要信息JSON")
    private String abstractInfo;

    @Schema(description = "已消耗时间")
    private String consumeTime;

    @Schema(description = "是否已读: 0-未读, 1-已读")
    private String readFlag;
}
