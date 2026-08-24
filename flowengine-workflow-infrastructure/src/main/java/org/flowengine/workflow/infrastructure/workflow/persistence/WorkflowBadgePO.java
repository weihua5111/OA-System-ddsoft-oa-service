package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 角标持久化对象 - 对应 fe_workflow_badge 表
 */
@Data
@TableName("fe_workflow_badge")
public class WorkflowBadgePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程定义ID */
    @TableField("proc_id")
    private String procId;

    /** 用户ID */
    @TableField("user_id")
    private Long userId;

    /** 待办数量 */
    @TableField("todo_count")
    private Integer todoCount;

    /** 已办数量 */
    @TableField("done_count")
    private Integer doneCount;

    /** 抄送数量 */
    @TableField("cc_count")
    private Integer ccCount;

    /** 总数量 */
    @TableField("total_count")
    private Integer totalCount;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;
}
