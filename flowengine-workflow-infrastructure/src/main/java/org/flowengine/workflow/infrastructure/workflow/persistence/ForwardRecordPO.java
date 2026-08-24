package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 任务转发记录持久化对象
 * 用于记录任务转发历史，保留原办理人的办理权限
 */
@Data
@TableName("fe_wf_forward_record")
public class ForwardRecordPO {

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 转发记录ID */
    @TableField("forward_record_id")
    private String forwardRecordId;

    /** 流程实例ID */
    @TableField("inst_id")
    private String instId;

    /** 流程Key */
    @TableField("proc_key")
    private String procKey;

    /** 步骤ID */
    @TableField("step_id")
    private String stepId;

    /** 步骤名称 */
    @TableField("step_name")
    private String stepName;

    /** 原任务ID */
    @TableField("task_id")
    private String taskId;

    /** 原办理人ID */
    @TableField("from_user_id")
    private String fromUserId;

    /** 原办理人用户名 */
    @TableField("from_user_name")
    private String fromUserName;

    /** 原办理人部门 */
    @TableField("from_dept_name")
    private String fromDeptName;

    /** 转发目标用户ID */
    @TableField("to_user_id")
    private String toUserId;

    /** 转发目标用户名 */
    @TableField("to_user_name")
    private String toUserName;

    /** 转发目标部门 */
    @TableField("to_dept_name")
    private String toDeptName;

    /** 转发人ID（谁转发的） */
    @TableField("forward_user_id")
    private String forwardUserId;

    /** 转发人用户名 */
    @TableField("forward_user_name")
    private String forwardUserName;

    /** 转发时间 */
    @TableField("forward_time")
    private LocalDateTime forwardTime;

    /** 转发意见 */
    @TableField("forward_opinion")
    private String forwardOpinion;

    /** 转发状态: 0-待处理, 1-已处理, 2-已取消 */
    @TableField("forward_status")
    private Integer forwardStatus;

    /** 处理时间 */
    @TableField("handle_time")
    private LocalDateTime handleTime;

    /** 处理结果 */
    @TableField("handle_result")
    private String handleResult;

    /** 是否保留原办理人权限: 0-不保留, 1-保留 */
    @TableField("keep_original_permission")
    private Integer keepOriginalPermission;

    /** 原办理人是否仍可办理: 0-不可, 1-可 */
    @TableField("original_can_handle")
    private Integer originalCanHandle;

    /** 新任务ID（目标用户看到的任务） */
    @TableField("new_task_id")
    private String newTaskId;

    /** 转发层级: 1-直接转发, 2-二次转发... */
    @TableField("forward_level")
    private Integer forwardLevel;

    /** 上级转发记录ID */
    @TableField("parent_forward_id")
    private String parentForwardId;

    /** 流程变量快照（JSON格式） */
    @TableField("variables_snapshot")
    private String variablesSnapshot;

    /** 抄送通知: 0-不通知, 1-通知原办理人, 2-通知双方 */
    @TableField("notify_status")
    private Integer notifyStatus;

    /** 备注 */
    @TableField("remark")
    private String remark;

    /** 删除标志: 0-正常, 1-已删除 */
    @TableField("del_flag")
    private Integer delFlag;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;
}
