package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 条件表达式DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(name = "ConditionExpressionDTO", description = "条件表达式DTO")
public class ConditionExpressionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "表达式ID")
    private Long id;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "源步骤ID（路由来源步骤）")
    private String sourceStepId;

    @Schema(description = "目标步骤ID")
    private String targetStepId;

    @Schema(description = "流程顺序")
    private Integer flowSequence;

    @Schema(description = "表达式类型: CONDITION-条件, ASSIGNEE-办理人, ROUTING-路由")
    private String expressionType;

    @Schema(description = "表达式内容（JSON格式存储条件表达式）")
    private String expressionContent;

    @Schema(description = "表达式描述")
    private String expressionDesc;

    @Schema(description = "优先级（数值越小优先级越高）")
    private Integer priority;

    @Schema(description = "是否为默认路由: 0-否, 1-是")
    private Integer isDefault;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private String updateTime;

    @Schema(description = "备注")
    private String remark;
}
