package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * OA任务PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_task")
@KeySequence("fe_oa_task_seq")
public class OaTaskPO extends OaBasePO {

    @TableField("task_name")
    private String taskName;

    @TableField("task_no")
    private String taskNo;

    @TableField("project_id")
    private String projectId;

    @TableField("stage_id")
    private String stageId;

    @TableField("parent_id")
    private String parentId;

    @TableField("priority")
    private String priority;

    @TableField("status")
    private String status;

    @TableField("read_flag")
    private String readFlag;

    @TableField("progress")
    private Integer progress;

    @TableField("executor_id")
    private String executorId;

    @TableField("executor_name")
    private String executorName;

    @TableField("plan_begin_date")
    private LocalDate planBeginDate;

    @TableField("plan_end_date")
    private LocalDate planEndDate;

    @TableField("actual_begin_date")
    private LocalDate actualBeginDate;

    @TableField("actual_end_date")
    private LocalDate actualEndDate;

    @TableField("estimate_hours")
    private BigDecimal estimateHours;

    @TableField("actual_hours")
    private BigDecimal actualHours;

    @TableField("description")
    private String description;

    @TableField("sort")
    private Integer sort;

    @TableField("finish_date")
    private LocalDateTime finishDate;

    @TableField("finish_user")
    private String finishUser;

    // Controller 别名方法
    private String nodeId;
    private String label;
    private String color;
    private Integer commentType;
    private Integer isTask;
    private String title;
    private String comment;
    private String memo;
    private String emergenry;
    private String type;
    private Integer workHour;
    private java.time.LocalDateTime startDate;
    private java.time.LocalDateTime deadline;
    private String projectStageId;

    public String getNodeId() { return nodeId; }
    public void setNodeId(String nodeId) { this.nodeId = nodeId; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public Integer getCommentType() { return commentType; }
    public void setCommentType(Integer commentType) { this.commentType = commentType; }
    public void setCommentType(int commentType) { this.commentType = commentType; }
    public Integer getIsTask() { return isTask; }
    public void setIsTask(Integer isTask) { this.isTask = isTask; }
    public void setIsTask(int isTask) { this.isTask = isTask; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }
    public String getEmergenry() { return emergenry; }
    public void setEmergenry(String emergenry) { this.emergenry = emergenry; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public Integer getWorkHour() { return workHour; }
    public void setWorkHour(Integer workHour) { this.workHour = workHour; }
    public java.time.LocalDateTime getStartDate() { return startDate; }
    public void setStartDate(java.time.LocalDateTime startDate) { this.startDate = startDate; }
    public java.time.LocalDateTime getDeadline() { return deadline; }
    public void setDeadline(java.time.LocalDateTime deadline) { this.deadline = deadline; }
    public String getProjectStageId() { return projectStageId; }
    public void setProjectStageId(String projectStageId) { this.projectStageId = projectStageId; }
}
