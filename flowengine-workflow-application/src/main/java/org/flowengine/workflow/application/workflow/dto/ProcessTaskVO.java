package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 流程任务VO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "流程任务响应对象")
public class ProcessTaskVO {
    @Schema(description = "任务ID")
    private String taskId;

    @Schema(description = "任务名称")
    private String taskName;

    @Schema(description = "任务定义Key")
    private String taskDefKey;

    @Schema(description = "流程实例ID")
    private String procInstId;

    @Schema(description = "流程定义ID")
    private String procDefId;

    @Schema(description = "流程定义Key")
    private String procDefKey;

    @Schema(description = "实例名称")
    private String procInstName;

    @Schema(description = "任务状态: 0-未签收, 1-已签收, 2-已完成")
    private Integer status;

    @Schema(description = "任务类型: normal-普通, counterSign-会签, parallelSign-并行签")
    private String taskType;

    @Schema(description = "任务节点类型: start-开始节点, userTask-用户任务, serviceTask-服务任务, end-结束节点")
    private String nodeType;

    @Schema(description = "办理人用户ID")
    private String assignee;

    @Schema(description = "办理人名称")
    private String assigneeName;

    @Schema(description = "候选用户ID列表")
    private String candidateUsers;

    @Schema(description = "候选用户名称列表")
    private String candidateUserNames;

    @Schema(description = "候选角色ID列表")
    private String candidateGroups;

    @Schema(description = "候选角色名称列表")
    private String candidateGroupNames;

    @Schema(description = "任务创建时间")
    private LocalDateTime createTime;

    @Schema(description = "任务完成时间")
    private LocalDateTime endTime;

    @Schema(description = "任务到期时间")
    private LocalDateTime dueDate;

    @Schema(description = "优先级别: low-低, normal-普通, high-高, urgent-紧急")
    private String priority;

    @Schema(description = "业务Key")
    private String businessKey;

    @Schema(description = "业务类型")
    private String businessType;

    @Schema(description = "发起人")
    private String starter;

    @Schema(description = "发起人名称")
    private String starterName;
}