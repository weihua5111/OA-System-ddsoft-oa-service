package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

@Schema(name = "ConditionExpressionDTO", description = "条件表达式DTO")
public class ConditionExpressionDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @Schema(description = "条件表达式ID")
    private Long id;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "源步骤ID（路由来自源步骤）")
    private String sourceStepId;

    @Schema(description = "目标步骤ID")
    private String targetStepId;

    @Schema(description = "流程顺序")
    private Integer flowSequence;

    @Schema(description = "条件表达式类型: CONDITION-条件, ASSIGNEE-办理人, ROUTING-路由")
    private String expressionType;

    @Schema(description = "条件表达式内容（JSON格式存储条件表达式）")
    private String expressionContent;

    @Schema(description = "条件表达式描述")
    private String expressionDesc;

    @Schema(description = "优先级（数值越小优先级越高）")
    private Integer priority;

    @Schema(description = "是否为默认路由: 0-否, 1-是")
    private Integer isDefault;

    @Schema(description = "创建人")
    private String createBy;

    @Schema(description = "更新人")
    private String updateBy;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新时间")
    private String updateTime;

    @Schema(description = "备注")
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getDefinitionId() { return definitionId; }
    public void setDefinitionId(String definitionId) { this.definitionId = definitionId; }
    public String getStepId() { return stepId; }
    public void setStepId(String stepId) { this.stepId = stepId; }
    public String getSourceStepId() { return sourceStepId; }
    public void setSourceStepId(String sourceStepId) { this.sourceStepId = sourceStepId; }
    public String getTargetStepId() { return targetStepId; }
    public void setTargetStepId(String targetStepId) { this.targetStepId = targetStepId; }
    public Integer getFlowSequence() { return flowSequence; }
    public void setFlowSequence(Integer flowSequence) { this.flowSequence = flowSequence; }
    public String getExpressionType() { return expressionType; }
    public void setExpressionType(String expressionType) { this.expressionType = expressionType; }
    public String getExpressionContent() { return expressionContent; }
    public void setExpressionContent(String expressionContent) { this.expressionContent = expressionContent; }
    public String getExpressionDesc() { return expressionDesc; }
    public void setExpressionDesc(String expressionDesc) { this.expressionDesc = expressionDesc; }
    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }
    public Integer getIsDefault() { return isDefault; }
    public void setIsDefault(Integer isDefault) { this.isDefault = isDefault; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public String getCreateTime() { return createTime; }
    public void setCreateTime(String createTime) { this.createTime = createTime; }
    public String getUpdateTime() { return updateTime; }
    public void setUpdateTime(String updateTime) { this.updateTime = updateTime; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
