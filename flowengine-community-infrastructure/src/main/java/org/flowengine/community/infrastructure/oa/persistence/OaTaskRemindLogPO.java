package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * OA任务提醒日志PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_task_remind_log")
@KeySequence("fe_oa_task_remind_log_seq")
public class OaTaskRemindLogPO extends OaBasePO {

    @TableField("task_id")
    private String taskId;

    @TableField("remind_time")
    private LocalDateTime remindTime;

    @TableField("remind_type")
    private String remindType;

    @TableField("status")
    private String status;
}
