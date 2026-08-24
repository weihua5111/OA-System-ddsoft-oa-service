package org.flowengine.community.domain.model.oa.task;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * OA任务聚合根
 */
public class TaskAggregate {

    private String id;
    private String taskName;
    private String taskNo;
    private String projectId;
    private String stageId;
    private String parentId;
    private String priority;
    private String status;
    private String readFlag;
    private Integer progress;
    private String executorId;
    private String executorName;
    private LocalDate planBeginDate;
    private LocalDate planEndDate;
    private LocalDate actualBeginDate;
    private LocalDate actualEndDate;
    private BigDecimal estimateHours;
    private BigDecimal actualHours;
    private String description;
    private Integer sort;
    private LocalDateTime finishDate;
    private String finishUser;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;

    public TaskAggregate() {
    }

    public TaskAggregate(String id) {
        this.id = id;
    }

    public void markAsRead() {
        this.readFlag = "1";
    }

    public void complete(String userId) {
        this.status = "3";
        this.finishDate = LocalDateTime.now();
        this.finishUser = userId;
    }

    public boolean isOverdue() {
        if (planEndDate == null || "3".equals(status)) {
            return false;
        }
        return LocalDate.now().isAfter(planEndDate);
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTaskName() { return taskName; }
    public void setTaskName(String taskName) { this.taskName = taskName; }
    public String getTaskNo() { return taskNo; }
    public void setTaskNo(String taskNo) { this.taskNo = taskNo; }
    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }
    public String getStageId() { return stageId; }
    public void setStageId(String stageId) { this.stageId = stageId; }
    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getReadFlag() { return readFlag; }
    public void setReadFlag(String readFlag) { this.readFlag = readFlag; }
    public Integer getProgress() { return progress; }
    public void setProgress(Integer progress) { this.progress = progress; }
    public String getExecutorId() { return executorId; }
    public void setExecutorId(String executorId) { this.executorId = executorId; }
    public String getExecutorName() { return executorName; }
    public void setExecutorName(String executorName) { this.executorName = executorName; }
    public LocalDate getPlanBeginDate() { return planBeginDate; }
    public void setPlanBeginDate(LocalDate planBeginDate) { this.planBeginDate = planBeginDate; }
    public LocalDate getPlanEndDate() { return planEndDate; }
    public void setPlanEndDate(LocalDate planEndDate) { this.planEndDate = planEndDate; }
    public LocalDate getActualBeginDate() { return actualBeginDate; }
    public void setActualBeginDate(LocalDate actualBeginDate) { this.actualBeginDate = actualBeginDate; }
    public LocalDate getActualEndDate() { return actualEndDate; }
    public void setActualEndDate(LocalDate actualEndDate) { this.actualEndDate = actualEndDate; }
    public BigDecimal getEstimateHours() { return estimateHours; }
    public void setEstimateHours(BigDecimal estimateHours) { this.estimateHours = estimateHours; }
    public BigDecimal getActualHours() { return actualHours; }
    public void setActualHours(BigDecimal actualHours) { this.actualHours = actualHours; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public LocalDateTime getFinishDate() { return finishDate; }
    public void setFinishDate(LocalDateTime finishDate) { this.finishDate = finishDate; }
    public String getFinishUser() { return finishUser; }
    public void setFinishUser(String finishUser) { this.finishUser = finishUser; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
