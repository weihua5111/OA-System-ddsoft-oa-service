package org.flowengine.application.oa.project.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 项目任务项DTO
 */
public class ProjectTaskItemDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 任务ID */
    private String id;

    /** 项目ID */
    private String projectId;

    /** 里程碑ID */
    private String milestoneId;

    /** 里程碑名称 */
    private String milestoneName;

    /** 任务编号 */
    private String taskNo;

    /** 任务名称 */
    private String name;

    /** 任务描述 */
    private String description;

    /** 状态 */
    private Integer status;

    /** 状态名称 */
    private String statusName;

    /** 优先级 */
    private Integer priority;

    /** 优先级名称 */
    private String priorityName;

    /** 开始日期 */
    private String beginDate;

    /** 结束日期 */
    private String endDate;

    /** 负责人ID */
    private String assigneeId;

    /** 负责人名称 */
    private String assigneeName;

    /** 负责人头像 */
    private String assigneeImage;

    /** 进度 */
    private Integer progress;

    /** 子任务数量 */
    private Integer subtaskCount;

    /** 已完成子任务数量 */
    private Integer completedSubtaskCount;

    /** 排序号 */
    private Integer sort;

    /** 创建时间 */
    private String createTime;

    public ProjectTaskItemDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }

    public String getMilestoneId() { return milestoneId; }
    public void setMilestoneId(String milestoneId) { this.milestoneId = milestoneId; }

    public String getMilestoneName() { return milestoneName; }
    public void setMilestoneName(String milestoneName) { this.milestoneName = milestoneName; }

    public String getTaskNo() { return taskNo; }
    public void setTaskNo(String taskNo) { this.taskNo = taskNo; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getStatusName() { return statusName; }
    public void setStatusName(String statusName) { this.statusName = statusName; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public String getPriorityName() { return priorityName; }
    public void setPriorityName(String priorityName) { this.priorityName = priorityName; }

    public String getBeginDate() { return beginDate; }
    public void setBeginDate(String beginDate) { this.beginDate = beginDate; }

    public String getEndDate() { return endDate; }
    public void setEndDate(String endDate) { this.endDate = endDate; }

    public String getAssigneeId() { return assigneeId; }
    public void setAssigneeId(String assigneeId) { this.assigneeId = assigneeId; }

    public String getAssigneeName() { return assigneeName; }
    public void setAssigneeName(String assigneeName) { this.assigneeName = assigneeName; }

    public String getAssigneeImage() { return assigneeImage; }
    public void setAssigneeImage(String assigneeImage) { this.assigneeImage = assigneeImage; }

    public Integer getProgress() { return progress; }
    public void setProgress(Integer progress) { this.progress = progress; }

    public Integer getSubtaskCount() { return subtaskCount; }
    public void setSubtaskCount(Integer subtaskCount) { this.subtaskCount = subtaskCount; }

    public Integer getCompletedSubtaskCount() { return completedSubtaskCount; }
    public void setCompletedSubtaskCount(Integer completedSubtaskCount) { this.completedSubtaskCount = completedSubtaskCount; }

    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }

    public String getCreateTime() { return createTime; }
    public void setCreateTime(String createTime) { this.createTime = createTime; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProjectTaskItemDTO that = (ProjectTaskItemDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "ProjectTaskItemDTO{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", status=" + status +
                ", progress=" + progress +
                '}';
    }
}
