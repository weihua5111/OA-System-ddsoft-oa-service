package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;

/**
 * 步骤定义保存请求
 */
@Data
@Schema(name = "StepDefinitionSaveRequest", description = "步骤定义保存请求")
public class StepDefinitionSaveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "步骤ID(更新时必填)")
    private Long stepId;

    @Schema(description = "流程定义ID", required = true)
    private String definitionId;

    @Schema(description = "步骤Key")
    private String stepKey;

    @Schema(description = "步骤名称", required = true)
    private String stepName;

    @Schema(description = "步骤类型: NORMAL-普通, SIGN-会签, COUNTERSIGN-加签")
    private String stepType;

    @Schema(description = "步骤顺序")
    private Integer stepOrder;

    @Schema(description = "办理人类型: USER-用户, ROLE-角色, DEPT-部门")
    private String assigneeType;

    @Schema(description = "办理人值(JSON数组)")
    private String assigneeValue;

    @Schema(description = "表单ID")
    private String formId;

    @Schema(description = "时限(小时)")
    private Integer timeLimit;

    @Schema(description = "超时动作")
    private String timeLimitAction;

    @Schema(description = "允许退回")
    private Boolean allowBack;

    @Schema(description = "允许转派")
    private Boolean allowTransfer;

    @Schema(description = "允许抄送")
    private Boolean allowCc;
}
