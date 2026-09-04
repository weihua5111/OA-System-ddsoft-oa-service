package org.flowengine.workflow.domain.model.definition;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 工作名称表达式领域模型（对应 fe_workflow_work_name_expression 表）
 * <p>
 * 每个流程定义可配置多条工作名称表达式，用户发起流程时按默认表达式
 * 生成工作名称（如"报销审批-张三-20260904"）。
 *
 * @author Devin
 * @date 2026-09-04
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkNameExpression {

    /** 主键 */
    private Long id;

    /** 流程定义 ID */
    private String procId;

    /** 表达式文本 */
    private String expressionText;

    /** 表达式名称 */
    private String expressionName;

    /** 是否默认 */
    private Boolean isDefault;

    /** 创建人 */
    private Long createUser;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
