package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程抄送持久化对象 - 对应 fe_wf_inst_cc 表
 */
@Data
@TableName("fe_wf_inst_cc")
public class InstCCPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 实例ID */
    @TableField("inst_id")
    private String instId;

    /** 步骤ID */
    @TableField("step_id")
    private String stepId;

    /** 步骤名称 */
    @TableField("step_name")
    private String stepName;

    /** 任务ID */
    @TableField("task_id")
    private String taskId;

    /** 抄送人ID */
    @TableField("cc_form_user_id")
    private String ccFormUserId;

    /** 被抄送人ID */
    @TableField("cc_to_user_id")
    private String ccToUserId;

    /** 被抄送人ID（兼容oa-jees…系统） */
    @TableField("cc_user_id")
    private String ccUserId;

    /** 操作人（兼容） */
    @TableField("operator")
    private String operator;

    /** 抄送意见 */
    @TableField("opinion")
    private String opinion;

    /** 抄送时间 */
    @TableField("cc_time")
    private LocalDateTime ccTime;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 是否已读: 0-未读, 1-已读 */
    @TableField("read_status")
    private Integer readStatus;

    /** 读取时间 */
    @TableField("read_time")
    private LocalDateTime readTime;

    /** 删除标志: 0-正常, 1-已删除 */
    @TableLogic
    @TableField("del_flag")
    private Integer delFlag;

    // ========== 关联查询字段（不映射数据库列）==========
    /** 流程名称 */
    @TableField(exist = false)
    private String procName;

    /** 标题 */
    @TableField(exist = false)
    private String title;

    /** 发起人ID */
    @TableField(exist = false)
    private String starterId;

    /** 发起人名称 */
    @TableField(exist = false)
    private String starterName;

    /** 紧急程度 */
    @TableField(exist = false)
    private String urgency;

    /** 流程定义ID */
    @TableField(exist = false)
    private String procId;
}
