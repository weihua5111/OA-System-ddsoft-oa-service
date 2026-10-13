package org.flowengine.workflow.domain.model.definition;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 条件表达式领域模型（对应 fe_wf_condition_expr 表）
 * <p>
 * 字段与 {@code ConditionExpressionPO} 逐字同名、顺序一致：一对一无增减，
 * 避免 PO↔领域模型互转时静默漏字段。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConditionExpression {

    /** 主键 */
    private Long id;

    /** 流程定义ID */
    private String definitionId;

    /** 步骤ID */
    private String stepId;

    /** 源步骤ID（路由来判定） */
    private String sourceStepId;

    /** 目标步骤ID */
    private String targetStepId;

    /** 流程顺序 */
    private Integer flowSequence;

    /** 表达式类型: CONDITION-条件, ASSIGNEE-办理人, ROUTING-路由 */
    private String expressionType;

    /** 表达式内容（JSON格式存储条件表达式） */
    private String expressionContent;

    /** 表达式描述 */
    private String expressionDesc;

    /** 优先级别（数值越小优先级越高） */
    private Integer priority;

    /** 是否为默认路由: 0-否, 1-是 */
    private Integer isDefault;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-未删除, 1-已删除 */
    private Integer delFlag;

    /** 备注 */
    private String remark;
}