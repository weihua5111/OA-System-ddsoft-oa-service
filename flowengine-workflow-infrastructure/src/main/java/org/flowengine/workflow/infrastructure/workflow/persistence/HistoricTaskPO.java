package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 历史任务持久化对象 - 对应 flowable act_hi_taskinst 表的扩展数据
 */
@Data
@TableName("fe_wf_historic_task")
public class HistoricTaskPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 历史任务ID */
    @TableField("historic_task_id")
    private String historicTaskId;

    /** 实例ID */
    @TableField("inst_id")
    private String instId;

    /** 流程定义ID */
    @TableField("proc_def_id")
    private String procDefId;

    /** 任务定义Key */
    @TableField("task_definition_key")
    private String taskDefinitionKey;

    /** 任务名称 */
    @TableField("task_name")
    private String taskName;

    /** 办理人ID */
    @TableField("assignee")
    private String assignee;

    /** 开始时间 */
    @TableField("start_time")
    private LocalDateTime startTime;

    /** 结束时间 */
    @TableField("end_time")
    private LocalDateTime endTime;

    /** 删除原因 */
    @TableField("delete_reason")
    private String deleteReason;

    /** 流程定义Key */
    @TableField("proc_key")
    private String procKey;

    /** 步骤ID */
    @TableField("step_id")
    private String stepId;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;
}
