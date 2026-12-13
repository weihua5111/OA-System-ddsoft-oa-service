package org.flowengine.workflow.domain.model.definition;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 步骤定义领域行模型（AD-002 第十四批）。
 *
 * <p>对应 {@code fe_wf_step_definition} 表中 {@code StepDefinitionApplicationService}
 * 实际读写的 21 个字段投影（字段集与服务原直连
 * {@code infrastructure.workflow.persistence.step.StepDefinitionPO} 的触碰面差分=0，
 * 含 updateTime）。原 PO 其余 17 个字段（candidateUsers/priority/allowDelegate/
 * extensionElements 等）服务从不读写、恒为 null，投影不承载——插入/更新时它们依旧
 * 保持 null 交由 MyBatis-Plus NOT_NULL 策略吃库默认值，列集与迁移前逐字一致。
 *
 * <p><b>为什么不是复用 {@link StepDefinition}</b>：后者绑定
 * {@code persistence.StepDefinitionPO} 那条重复登记映射线（allowBack 等为 String 口径、
 * 含 tenantId/formKey/nextSteps 字段、查询走 XML），与本服务的
 * {@code persistence.step.StepDefinitionPO} 映射线（Boolean allow*、procId→model_id、
 * 注解 SQL）字段类型与 SQL 口径均不等价，强行复用会改变落库行为，故按
 * {@link WorkflowStepDefinition} 先例新建独立行模型。
 */
@Data
public class WfStepDefinition implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID（新增时 null，由 ASSIGN_ID 回填） */
    private Long id;

    /** 步骤ID */
    private String stepId;

    /** 流程定义ID */
    private String definitionId;

    /** 流程ID（映射 model_id 列，兼容历史系统） */
    private String procId;

    /** 步骤名称 */
    private String stepName;

    /** 步骤Key */
    private String stepKey;

    /** 步骤类型: NORMAL-普通, SIGN-会签, COUNTERSIGN-加签 */
    private String stepType;

    /** 步骤顺序（PO 上 exist=false，依赖注解 SQL 结果集自动映射） */
    private Integer stepOrder;

    /** 办理人类型 */
    private String assigneeType;

    /** 办理人值（映射 assignee_expression 列） */
    private String assigneeValue;

    /** 表单ID（映射 form_key 列） */
    private String formId;

    /** 时限（PO 上 exist=false，旧结构遗留列） */
    private Integer dueDate;

    /** 超时动作（PO 上 exist=false，旧结构遗留列） */
    private String timeoutAction;

    /** 允许退回 */
    private Boolean allowBack;

    /** 允许转派 */
    private Boolean allowTransfer;

    /** 状态: DRAFT/ACTIVE/DISABLED（PO 上 exist=false，表无此列，不落库） */
    private String status;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
