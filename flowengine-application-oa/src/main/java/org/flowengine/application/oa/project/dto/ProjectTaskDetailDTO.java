package org.flowengine.application.oa.project.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * 项目任务详情DTO
 */
public class ProjectTaskDetailDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 任务ID */
    private String id;

    /** 项目ID */
    private String projectId;

    /** 项目名称 */
    private String projectName;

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

    /** 实际开始日期 */
    private String actualBeginDate;

    /** 实际结束日期 */
    private String actualEndDate;

    /** 预计工时 */
    private BigDecimal estimatedTime;

    /** 实际工时 */
    private BigDecimal actualTime;

    /** 进度 */
    private Integer progress;

    /** 负责人ID */
    private String assigneeId;

    /** 负责人名称 */
    private String assigneeName;

    /** 负责人头像 */
    private String assigneeImage;

    /** 子任务数量 */
    private Integer subtaskCount;

    /** 已完成子任务数量 */
    private Integer completedSubtaskCount;

    /** 子任务列表 */
    private List<ProjectTaskItemDTO> children;

    /** 排序号 */
    private Integer sort;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private String createTime;

    /** 更新时间 */
    private String updateTime;

    /** 备注 */
    private String remark;

    public ProjectTaskDetailDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }

    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }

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

    public String getActualBeginDate() { return actualBeginDate; }
    public void setActualBeginDate(String actualBeginDate) { this.actualBeginDate = actualBeginDate; }

    public String getActualEndDate() { return actualEndDate; }
    public void setActualEndDate(String actualEndDate) { this.actualEndDate = actualEndDate; }

    public BigDecimal getEstimatedTime() { return estimatedTime; }
    public void setEstimatedTime(BigDecimal estimatedTime) { this.estimatedTime = estimatedTime; }

    public BigDecimal getActualTime() { return actualTime; }
    public void setActualTime(BigDecimal actualTime) { this.actualTime = actualTime; }

    public Integer getProgress() { return progress; }
    public void setProgress(Integer progress) { this.progress = progress; }

    public String getAssigneeId() { return assigneeId; }
    public void setAssigneeId(String assigneeId) { this.assigneeId = assigneeId; }

    public String getAssigneeName() { return assigneeName; }
    public void setAssigneeName(String assigneeName) { this.assigneeName = assigneeName; }

    public String getAssigneeImage() { return assigneeImage; }
    public void setAssigneeImage(String assigneeImage) { this.assigneeImage = assigneeImage; }

    public Integer getSubtaskCount() { return subtaskCount; }
    public void setSubtaskCount(Integer subtaskCount) { this.subtaskCount = subtaskCount; }

    public Integer getCompletedSubtaskCount() { return completedSubtaskCount; }
    public void setCompletedSubtaskCount(Integer completedSubtaskCount) { this.completedSubtaskCount = completedSubtaskCount; }

    public List<ProjectTaskItemDTO> getChildren() { return children; }
    public void setChildren(List<ProjectTaskItemDTO> children) { this.children = children; }

    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public String getCreateTime() { return createTime; }
    public void setCreateTime(String createTime) { this.createTime = createTime; }

    public String getUpdateTime() { return updateTime; }
    public void setUpdateTime(String updateTime) { this.updateTime = updateTime; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProjectTaskDetailDTO that = (ProjectTaskDetailDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "ProjectTaskDetailDTO{" +
                "id='" + id + '\'' +
                ", projectId='" + projectId + '\'' +
                ", name='" + name + '\'' +
                ", status=" + status +
                '}';
    }
}
