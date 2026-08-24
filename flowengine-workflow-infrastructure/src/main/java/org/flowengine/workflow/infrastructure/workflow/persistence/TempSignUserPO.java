package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 临时会签人持久化对象
 * 用于在会签场景下动态增加临时签收人
 * 临时会签人不影响原会签逻辑，只作为额外审批人
 */
@Data
@TableName("fe_wf_temp_sign_user")
public class TempSignUserPO {

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 临时会签人ID */
    @TableField("temp_sign_user_id")
    private String tempSignUserId;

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

    /** 临时会签人用户ID */
    @TableField("user_id")
    private String userId;

    /** 临时会签人用户名 */
    @TableField("user_name")
    private String userName;

    /** 所属会签组的任务ID */
    @TableField("task_id")
    private String taskId;

    /** 原会签任务ID */
    @TableField("parent_task_id")
    private String parentTaskId;

    /** 添加人ID（谁添加的） */
    @TableField("add_user_id")
    private String addUserId;

    /** 添加人用户名 */
    @TableField("add_user_name")
    private String addUserName;

    /** 添加时间 */
    @TableField("add_time")
    private LocalDateTime addTime;

    /** 办理状态: 0-待办理, 1-已办理, 2-已跳过 */
    @TableField("deal_status")
    private Integer dealStatus;

    /** 办理时间 */
    @TableField("deal_time")
    private LocalDateTime dealTime;

    /** 办理意见 */
    @TableField("deal_opinion")
    private String dealOpinion;

    /** 审批结果 */
    @TableField("approval_result")
    private Integer approvalResult;

    /** 是否有效: 0-无效, 1-有效 */
    @TableField("valid_status")
    private Integer validStatus;

    /** 是否影响主流程: 0-不影响, 1-影响 */
    @TableField("affect_flow")
    private Integer affectFlow;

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
