package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 任务详情DTO - 用于任务办理页面
 *
 * @author ChenWeihua
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "任务详情")
public class TaskDetailDTO implements Serializable {

    @Schema(description = "任务ID")
    private String taskId;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "步骤名称")
    private String stepName;

    @Schema(description = "实例ID")
    private String instanceId;

    @Schema(description = "实例名称")
    private String instanceName;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "流程定义Key")
    private String definitionKey;

    @Schema(description = "流程定义名称")
    private String definitionName;

    @Schema(description = "业务标题")
    private String title;

    @Schema(description = "业务编号/流水号")
    private String businessKey;

    @Schema(description = "发起人ID")
    private String starterId;

    @Schema(description = "发起人名称")
    private String starterName;

    @Schema(description = "当前处理人ID")
    private String assigneeId;

    @Schema(description = "当前处理人名称")
    private String assigneeName;

    @Schema(description = "任务状态: pending-待处理, completed-已完成, rejected-已拒绝")
    private String status;

    @Schema(description = "紧急程度: 1-低, 2-一般, 3-高, 4-紧急")
    private Integer priority;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "接收时间")
    private String receiveTime;

    @Schema(description = "到期时间")
    private String dueDate;

    @Schema(description = "是否逾期")
    private Boolean overdue;

    @Schema(description = "是否可撤回")
    private Boolean withdrawable;

    @Schema(description = "是否可催办")
    private Boolean urgeable;

    @Schema(description = "是否可转发")
    private Boolean delegatable;

    @Schema(description = "是否可拒绝")
    private Boolean rejectable;

    @Schema(description = "是否可会签")
    private Boolean signable;

    @Schema(description = "表单ID")
    private String formId;

    @Schema(description = "表单版本")
    private String formVersion;

    @Schema(description = "表单配置JSON")
    private String formConfig;

    @Schema(description = "流程变量")
    private Map<String, Object> processVariables;

    @Schema(description = "审批历史")
    private List<HistoryStepDTO> historyList;

    @Schema(description = "流程进度SVG")
    private String traceSvg;
}
