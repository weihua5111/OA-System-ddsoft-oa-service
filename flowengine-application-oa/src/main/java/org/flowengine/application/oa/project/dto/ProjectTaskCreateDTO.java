package org.flowengine.application.oa.project.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * 项目任务创建/更新DTO
 */
public class ProjectTaskCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 任务ID(更新时必填) */
    private String id;

    /** 项目ID */
    private String projectId;

    /** 里程碑ID */
    private String milestoneId;

    /** 任务名称 */
    private String name;

    /** 任务描述 */
    private String description;

    /** 开始日期 */
    private String beginDate;

    /** 结束日期 */
    private String endDate;

    /** 预计工时 */
    private BigDecimal estimatedTime;

    /** 优先级(1-低, 2-中, 3-高, 4-紧急) */
    private Integer priority;

    /** 负责人ID */
    private String assigneeId;

    /** 负责人名称 */
    private String assigneeName;

    /** 负责人头像 */
    private String assigneeImage;

    /** 父任务ID */
    private String parentId;

    /** 排序号 */
    private Integer sort;

    /** 备注 */
    private String remark;

    public ProjectTaskCreateDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }

    public String getMilestoneId() { return milestoneId; }
    public void setMilestoneId(String milestoneId) { this.milestoneId = milestoneId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getBeginDate() { return beginDate; }
    public void setBeginDate(String beginDate) { this.beginDate = beginDate; }

    public String getEndDate() { return endDate; }
    public void setEndDate(String endDate) { this.endDate = endDate; }

    public BigDecimal getEstimatedTime() { return estimatedTime; }
    public void setEstimatedTime(BigDecimal estimatedTime) { this.estimatedTime = estimatedTime; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public String getAssigneeId() { return assigneeId; }
    public void setAssigneeId(String assigneeId) { this.assigneeId = assigneeId; }

    public String getAssigneeName() { return assigneeName; }
    public void setAssigneeName(String assigneeName) { this.assigneeName = assigneeName; }

    public String getAssigneeImage() { return assigneeImage; }
    public void setAssigneeImage(String assigneeImage) { this.assigneeImage = assigneeImage; }

    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }

    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProjectTaskCreateDTO that = (ProjectTaskCreateDTO) o;
        return Objects.equals(id, that.id) && Objects.equals(projectId, that.projectId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, projectId);
    }

    @Override
    public String toString() {
        return "ProjectTaskCreateDTO{" +
                "id='" + id + '\'' +
                ", projectId='" + projectId + '\'' +
                ", name='" + name + '\'' +
                ", priority=" + priority +
                '}';
    }
}
