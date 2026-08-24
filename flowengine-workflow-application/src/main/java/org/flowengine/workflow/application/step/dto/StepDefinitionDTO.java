package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 步骤定义DTO
 */
@Data
@Schema(name = "StepDefinitionDTO", description = "步骤定义DTO")
public class StepDefinitionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "流程定义ID（旧字段兼容）")
    private String procId;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "步骤Key")
    private String stepKey;

    @Schema(description = "步骤名称")
    private String stepName;

    @Schema(description = "步骤类型: NORMAL-普通, SIGN-会签")
    private String stepType;

    @Schema(description = "步骤顺序")
    private Integer stepOrder;

    @Schema(description = "办理人类型")
    private String assigneeType;

    @Schema(description = "办理人值")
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

    /**
     * 步骤配置（对齐 legacy：与 fe_wf_step_setting.step_set 合并返回）
     * <p>
     * 保存配置时写入 step_setting 表；查询时由 StepDefinitionApplicationService
     * 把对应记录的 stepSet 拼到每个步骤上，避免前端再发一次 stepSetting 接口。
     */
    @Schema(description = "步骤配置 JSON 字符串（与 fe_wf_step_setting.step_set 同源）")
    private String stepSet;
}
