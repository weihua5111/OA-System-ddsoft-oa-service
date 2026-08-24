package org.flowengine.community.domain.model.oa.project.aggregate;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 项目任务聚合根
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class ProjectTask {

    private Long id;
    private Long projectId;
    private Long milestoneId;
    private String taskNo;
    private String name;
    private String taskTitle;
    private String description;
    private String status;
    private Integer priority;
    private LocalDateTime beginDate;
    private LocalDateTime endDate;
    private LocalDateTime actualBeginDate;
    private LocalDateTime actualEndDate;
    private BigDecimal estimatedTime;
    private BigDecimal actualTime;
    private Integer progress;
    private Long assigneeId;
    private String assigneeName;
    private String assigneeImage;
    private Long parentId;
    private Integer level;
    private Boolean childTaskFlag;
    private Boolean commentFlag;
    private Boolean attachmentFlag;
    private Integer subtaskCount;
    private Integer completedSubtaskCount;
    private Integer sort;
    private Long stageId;
    private String stageName;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;

    public ProjectTask() {
    }

    public ProjectTask(Long id) {
        this.id = id;
    }

    public static ProjectTask create(Long projectId, String name, Long assigneeId, String assigneeName) {
        ProjectTask task = new ProjectTask();
        task.projectId = projectId;
        task.name = name;
        task.assigneeId = assigneeId;
        task.assigneeName = assigneeName;
        task.status = "pending";
        task.progress = 0;
        return task;
    }

    public void assign(Long userId, String userName) {
        this.assigneeId = userId;
        this.assigneeName = userName;
    }

    public void updateProgress(Integer progress) {
        this.progress = progress;
    }

    public void complete() {
        this.status = "completed";
        this.progress = 100;
        this.actualEndDate = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getMilestoneId() { return milestoneId; }
    public void setMilestoneId(Long milestoneId) { this.milestoneId = milestoneId; }
    public String getTaskNo() { return taskNo; }
    public void setTaskNo(String taskNo) { this.taskNo = taskNo; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTaskTitle() { return taskTitle; }
    public void setTaskTitle(String taskTitle) { this.taskTitle = taskTitle; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }
    public LocalDateTime getBeginDate() { return beginDate; }
    public void setBeginDate(LocalDateTime beginDate) { this.beginDate = beginDate; }
    public LocalDateTime getEndDate() { return endDate; }
    public void setEndDate(LocalDateTime endDate) { this.endDate = endDate; }
    public LocalDateTime getActualBeginDate() { return actualBeginDate; }
    public void setActualBeginDate(LocalDateTime actualBeginDate) { this.actualBeginDate = actualBeginDate; }
    public LocalDateTime getActualEndDate() { return actualEndDate; }
    public void setActualEndDate(LocalDateTime actualEndDate) { this.actualEndDate = actualEndDate; }
    public BigDecimal getEstimatedTime() { return estimatedTime; }
    public void setEstimatedTime(BigDecimal estimatedTime) { this.estimatedTime = estimatedTime; }
    public BigDecimal getActualTime() { return actualTime; }
    public void setActualTime(BigDecimal actualTime) { this.actualTime = actualTime; }
    public Integer getProgress() { return progress; }
    public void setProgress(Integer progress) { this.progress = progress; }
    public Long getAssigneeId() { return assigneeId; }
    public void setAssigneeId(Long assigneeId) { this.assigneeId = assigneeId; }
    public String getAssigneeName() { return assigneeName; }
    public void setAssigneeName(String assigneeName) { this.assigneeName = assigneeName; }
    public String getAssigneeImage() { return assigneeImage; }
    public void setAssigneeImage(String assigneeImage) { this.assigneeImage = assigneeImage; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public Integer getLevel() { return level; }
    public void setLevel(Integer level) { this.level = level; }
    public Boolean getChildTaskFlag() { return childTaskFlag; }
    public void setChildTaskFlag(Boolean childTaskFlag) { this.childTaskFlag = childTaskFlag; }
    public Boolean getCommentFlag() { return commentFlag; }
    public void setCommentFlag(Boolean commentFlag) { this.commentFlag = commentFlag; }
    public Boolean getAttachmentFlag() { return attachmentFlag; }
    public void setAttachmentFlag(Boolean attachmentFlag) { this.attachmentFlag = attachmentFlag; }
    public Integer getSubtaskCount() { return subtaskCount; }
    public void setSubtaskCount(Integer subtaskCount) { this.subtaskCount = subtaskCount; }
    public Integer getCompletedSubtaskCount() { return completedSubtaskCount; }
    public void setCompletedSubtaskCount(Integer completedSubtaskCount) { this.completedSubtaskCount = completedSubtaskCount; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public Long getStageId() { return stageId; }
    public void setStageId(Long stageId) { this.stageId = stageId; }
    public String getStageName() { return stageName; }
    public void setStageName(String stageName) { this.stageName = stageName; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
}
