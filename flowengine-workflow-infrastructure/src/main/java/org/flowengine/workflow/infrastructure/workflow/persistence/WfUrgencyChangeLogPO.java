package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 紧急程度变更日志持久化对象 - 对应 fe_wf_urgency_change_log 表
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_urgency_change_log")
public class WfUrgencyChangeLogPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 日志ID */
    @TableField("log_id")
    private String logId;

    /** 流程实例ID */
    @TableField("inst_id")
    private String instId;

    /** 流程定义ID */
    @TableField("proc_id")
    private String procId;

    /** 流程定义Key */
    @TableField("proc_key")
    private String procKey;

    /** 原紧急程度编码 */
    @TableField("old_urgency")
    private String oldUrgency;

    /** 原紧急程度名称 */
    @TableField("old_urgency_name")
    private String oldUrgencyName;

    /** 新紧急程度编码 */
    @TableField("new_urgency")
    private String newUrgency;

    /** 新紧急程度名称 */
    @TableField("new_urgency_name")
    private String newUrgencyName;

    /** 变更用户ID */
    @TableField("change_user_id")
    private String changeUserId;

    /** 变更用户昵称 */
    @TableField("change_user_name")
    private String changeUserName;

    /** 变更原因 */
    @TableField("change_reason")
    private String changeReason;

    /** 变更时间 */
    @TableField("change_time")
    private LocalDateTime changeTime;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 租户ID */
    @TableField("tenant_id")
    private Long tenantId;

    /** 删除标志: 0-正常, 1-已删除 */
    @TableField("del_flag")
    private Integer delFlag;
}
