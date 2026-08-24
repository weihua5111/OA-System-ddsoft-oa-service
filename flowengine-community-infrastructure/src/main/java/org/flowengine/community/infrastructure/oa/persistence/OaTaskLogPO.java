package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * OA任务日志PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_task_log")
@KeySequence("fe_oa_task_log_seq")
public class OaTaskLogPO extends OaBasePO {

    @TableField("task_id")
    private String taskId;

    @TableField("task_title")
    private String taskTitle;

    @TableField("action_type")
    private String actionType;

    @TableField("action_content")
    private String actionContent;

    @TableField("old_value")
    private String oldValue;

    @TableField("new_value")
    private String newValue;

    @TableField("operator_id")
    private String operatorId;

    @TableField("operator_name")
    private String operatorName;

    @TableField("operate_time")
    private LocalDateTime operateTime;
}
