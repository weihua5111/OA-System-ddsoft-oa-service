package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * OA项目任务PO
 */
@Data
@TableName("fe_oa_project_task")
public class FeOaProjectTaskPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    @TableField("project_id")
    private String projectId;

    @TableField("milestone_id")
    private String milestoneId;

    @TableField("task_no")
    private String taskNo;

    @TableField("name")
    private String name;

    @TableField("task_title")
    private String taskTitle;

    @TableField("description")
    private String description;

    @TableField("status")
    private String status;

    @TableField("priority")
    private Integer priority;

    @TableField("begin_date")
    private LocalDateTime beginDate;

    @TableField("end_date")
    private LocalDateTime endDate;

    @TableField("actual_begin_date")
    private LocalDateTime actualBeginDate;

    @TableField("actual_end_date")
    private LocalDateTime actualEndDate;

    @TableField("estimated_time")
    private BigDecimal estimatedTime;

    @TableField("actual_time")
    private BigDecimal actualTime;

    @TableField("progress")
    private Integer progress;

    @TableField("assignee_id")
    private String assigneeId;

    @TableField("assignee_name")
    private String assigneeName;

    @TableField("assignee_image")
    private String assigneeImage;

    @TableField("parent_id")
    private String parentId;

    @TableField("level")
    private Integer level;

    @TableField("child_task_flag")
    private String childTaskFlag;

    @TableField("comment_flag")
    private String commentFlag;

    @TableField("attachment_flag")
    private String attachmentFlag;

    @TableField("subtask_count")
    private Integer subtaskCount;

    @TableField("completed_subtask_count")
    private Integer completedSubtaskCount;

    @TableField("sort")
    private Integer sort;

    @TableField("stage_id")
    private String stageId;

    @TableField("stage_name")
    private String stageName;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String remark;
}
