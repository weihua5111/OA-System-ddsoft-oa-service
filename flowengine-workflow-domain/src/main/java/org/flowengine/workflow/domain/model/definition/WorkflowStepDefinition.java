package org.flowengine.workflow.domain.model.definition;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程步骤定义领域模型，对应 {@code fe_workflow_step_definition} 表。
 * <p>
 * 字段与 {@code WorkflowStepDefinitionPO} 逐字同名同序（id → updateTime），
 * 无 PO 后缀、无 MyBatis-Plus 注解，保持领域层零框架依赖。
 * <p>
 * 20261014-A0-2 第 6 批：{@code WorkflowStepDefinitionService} 的数据访问由
 * {@code WorkflowStepDefinitionMapper} 收敛到 {@code WorkflowStepDefinitionRepository} 端口。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkflowStepDefinition {

    /** 主键 */
    private Long id;

    /** 流程定义ID */
    private String procId;

    /** 步骤Key */
    private String stepKey;

    /** 步骤名称 */
    private String stepName;

    /** 步骤类型: NORMAL-普通, SIGN-会签, COUNTERSIGN-加签 */
    private String stepType;

    /** 步骤顺序 */
    private Integer stepOrder;

    /** 办理人类型: USER-用户, ROLE-角色, DEPT-部门 */
    private String assigneeType;

    /** 办理人值(JSON数组) */
    private String assigneeValue;

    /** 表单ID */
    private String formId;

    /** 时限(小时) */
    private Integer timeLimit;

    /** 超时动作 */
    private String timeLimitAction;

    /** 允许退回 */
    private Boolean allowBack;

    /** 允许转派 */
    private Boolean allowTransfer;

    /** 允许抄送 */
    private Boolean allowCc;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
