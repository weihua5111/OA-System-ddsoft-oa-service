package org.flowengine.application.oa.project.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 里程碑详情DTO
 */
public class MilestoneDetailDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 里程碑ID */
    private String id;

    /** 项目ID */
    private String projectId;

    /** 项目名称 */
    private String projectName;

    /** 里程碑名称 */
    private String milestoneName;

    /** 里程碑描述 */
    private String description;

    /** 计划日期 */
    private String planDate;

    /** 实际完成日期 */
    private String actualDate;

    /** 状态 */
    private Integer status;

    /** 状态名称 */
    private String statusName;

    /** 负责人ID */
    private String assigneeId;

    /** 负责人名称 */
    private String assigneeName;

    /** 负责人头像 */
    private String assigneeImage;

    /** 进度 */
    private Integer progress;

    /** 任务数量 */
    private Integer taskCount;

    /** 已完成任务数量 */
    private Integer completedTaskCount;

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

    public MilestoneDetailDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }

    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }

    public String getMilestoneName() { return milestoneName; }
    public void setMilestoneName(String milestoneName) { this.milestoneName = milestoneName; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getPlanDate() { return planDate; }
    public void setPlanDate(String planDate) { this.planDate = planDate; }

    public String getActualDate() { return actualDate; }
    public void setActualDate(String actualDate) { this.actualDate = actualDate; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getStatusName() { return statusName; }
    public void setStatusName(String statusName) { this.statusName = statusName; }

    public String getAssigneeId() { return assigneeId; }
    public void setAssigneeId(String assigneeId) { this.assigneeId = assigneeId; }

    public String getAssigneeName() { return assigneeName; }
    public void setAssigneeName(String assigneeName) { this.assigneeName = assigneeName; }

    public String getAssigneeImage() { return assigneeImage; }
    public void setAssigneeImage(String assigneeImage) { this.assigneeImage = assigneeImage; }

    public Integer getProgress() { return progress; }
    public void setProgress(Integer progress) { this.progress = progress; }

    public Integer getTaskCount() { return taskCount; }
    public void setTaskCount(Integer taskCount) { this.taskCount = taskCount; }

    public Integer getCompletedTaskCount() { return completedTaskCount; }
    public void setCompletedTaskCount(Integer completedTaskCount) { this.completedTaskCount = completedTaskCount; }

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
        MilestoneDetailDTO that = (MilestoneDetailDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "MilestoneDetailDTO{" +
                "id='" + id + '\'' +
                ", projectId='" + projectId + '\'' +
                ", milestoneName='" + milestoneName + '\'' +
                ", status=" + status +
                '}';
    }
}
