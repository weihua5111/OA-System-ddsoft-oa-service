package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 步骤定义持久化对象 - 对应 fe_workflow_step_definition 表
 */
@Data
@TableName("fe_workflow_step_definition")
public class WorkflowStepDefinitionPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程定义ID */
    @TableField("proc_id")
    private String procId;

    /** 步骤Key */
    @TableField("step_key")
    private String stepKey;

    /** 步骤名称 */
    @TableField("step_name")
    private String stepName;

    /** 步骤类型: NORMAL-普通, SIGN-会签, COUNTERSIGN-加签 */
    @TableField("step_type")
    private String stepType;

    /** 步骤顺序 */
    @TableField("step_order")
    private Integer stepOrder;

    /** 办理人类型: USER-用户, ROLE-角色, DEPT-部门 */
    @TableField("assignee_type")
    private String assigneeType;

    /** 办理人值(JSON数组) */
    @TableField("assignee_value")
    private String assigneeValue;

    /** 表单ID */
    @TableField("form_id")
    private String formId;

    /** 时限(小时) */
    @TableField("time_limit")
    private Integer timeLimit;

    /** 超时动作 */
    @TableField("time_limit_action")
    private String timeLimitAction;

    /** 允许退回 */
    @TableField("allow_back")
    private Boolean allowBack;

    /** 允许转派 */
    @TableField("allow_transfer")
    private Boolean allowTransfer;

    /** 允许抄送 */
    @TableField("allow_cc")
    private Boolean allowCc;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;
}
