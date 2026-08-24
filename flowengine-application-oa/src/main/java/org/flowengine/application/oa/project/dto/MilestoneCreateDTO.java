package org.flowengine.application.oa.project.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 里程碑创建/更新DTO
 */
public class MilestoneCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 里程碑ID(更新时必填) */
    private String id;

    /** 项目ID */
    private String projectId;

    /** 里程碑名称 */
    private String milestoneName;

    /** 里程碑描述 */
    private String description;

    /** 计划日期 */
    private String planDate;

    /** 负责人ID */
    private String assigneeId;

    /** 负责人名称 */
    private String assigneeName;

    /** 负责人头像 */
    private String assigneeImage;

    /** 排序号 */
    private Integer sort;

    /** 备注 */
    private String remark;

    public MilestoneCreateDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }

    public String getMilestoneName() { return milestoneName; }
    public void setMilestoneName(String milestoneName) { this.milestoneName = milestoneName; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getPlanDate() { return planDate; }
    public void setPlanDate(String planDate) { this.planDate = planDate; }

    public String getAssigneeId() { return assigneeId; }
    public void setAssigneeId(String assigneeId) { this.assigneeId = assigneeId; }

    public String getAssigneeName() { return assigneeName; }
    public void setAssigneeName(String assigneeName) { this.assigneeName = assigneeName; }

    public String getAssigneeImage() { return assigneeImage; }
    public void setAssigneeImage(String assigneeImage) { this.assigneeImage = assigneeImage; }

    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MilestoneCreateDTO that = (MilestoneCreateDTO) o;
        return Objects.equals(id, that.id) && Objects.equals(projectId, that.projectId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, projectId);
    }

    @Override
    public String toString() {
        return "MilestoneCreateDTO{" +
                "id='" + id + '\'' +
                ", projectId='" + projectId + '\'' +
                ", milestoneName='" + milestoneName + '\'' +
                '}';
    }
}
