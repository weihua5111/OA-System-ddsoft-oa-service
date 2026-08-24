package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 条件表达式持久化对象 - 对应 fe_wf_condition_expr 表
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_condition_expr")
public class ConditionExpressionPO {

    @TableId(type = IdType.ASSIGN_ID)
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
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志: 0-未删除, 1-已删除 */
    @TableLogic
    private Integer delFlag;

    /** 备注 */
    private String remark;
}
