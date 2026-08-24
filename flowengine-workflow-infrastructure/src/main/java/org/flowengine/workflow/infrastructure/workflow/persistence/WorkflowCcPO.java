package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程抄送持久化对象
 * 对应 fe_wf_cc 表
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_cc")
public class WorkflowCcPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 抄送ID */
    @TableField("cc_id")
    private String ccId;

    /** 流程实例ID */
    @TableField("inst_id")
    private String instId;

    /** 步骤实例ID */
    @TableField("step_inst_id")
    private String stepInstId;

    /** 任务ID */
    @TableField("task_id")
    private String taskId;

    /** 流程定义ID */
    @TableField("proc_id")
    private String procId;

    /** 流程名称 */
    @TableField("proc_name")
    private String procName;

    /** 步骤名称 */
    @TableField("step_name")
    private String stepName;

    /** 发起人ID */
    @TableField("starter_id")
    private String starterId;

    /** 发起人名称 */
    @TableField("starter_name")
    private String starterName;

    /** 发起时间 */
    @TableField("start_time")
    private LocalDateTime startTime;

    /** 标题 */
    @TableField("title")
    private String title;

    /** 紧急程度 */
    @TableField("urgency")
    private String urgency;

    /** 抄送人ID */
    @TableField("cc_user_id")
    private String ccUserId;

    /** 抄送人名称 */
    @TableField("cc_user_name")
    private String ccUserName;

    /** 抄送时间 */
    @TableField("cc_time")
    private LocalDateTime ccTime;

    /** 阅读状态: 0-未读, 1-已读 */
    @TableField("read_status")
    private Integer readStatus;

    /** 阅读时间 */
    @TableField("read_time")
    private LocalDateTime readTime;

    /** 租户ID */
    @TableField("tenant_id")
    private Long tenantId;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    @TableField("del_flag")
    private Integer delFlag;
}
