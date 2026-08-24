package org.flowengine.application.oa.project.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 项目项DTO
 */
public class ProjectItemDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 项目ID */
    private String id;

    /** 项目编号 */
    private String projectNo;

    /** 项目名称 */
    private String name;

    /** 项目类型 */
    private String type;

    /** 类型名称 */
    private String typeName;

    /** 项目状态 */
    private Integer status;

    /** 状态名称 */
    private String statusName;

    /** 负责人ID */
    private String principal;

    /** 负责人名称 */
    private String principalName;

    /** 负责人头像 */
    private String principalImage;

    /** 项目标签 */
    private String label;

    /** 项目颜色 */
    private String color;

    /** 收藏标记 */
    private String favorites;

    /** 进度 */
    private Integer progress;

    /** 开始时间 */
    private String startTime;

    /** 结束时间 */
    private String endTime;

    /** 任务数量 */
    private Integer taskCount;

    /** 已完成任务数量 */
    private Integer completedTaskCount;

    /** 里程碑数量 */
    private Integer milestoneCount;

    /** 已完成里程碑数量 */
    private Integer completedMilestoneCount;

    /** 成员数量 */
    private Integer memberCount;

    /** 创建时间 */
    private String createTime;

    public ProjectItemDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getProjectNo() { return projectNo; }
    public void setProjectNo(String projectNo) { this.projectNo = projectNo; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getTypeName() { return typeName; }
    public void setTypeName(String typeName) { this.typeName = typeName; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getStatusName() { return statusName; }
    public void setStatusName(String statusName) { this.statusName = statusName; }

    public String getPrincipal() { return principal; }
    public void setPrincipal(String principal) { this.principal = principal; }

    public String getPrincipalName() { return principalName; }
    public void setPrincipalName(String principalName) { this.principalName = principalName; }

    public String getPrincipalImage() { return principalImage; }
    public void setPrincipalImage(String principalImage) { this.principalImage = principalImage; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public String getFavorites() { return favorites; }
    public void setFavorites(String favorites) { this.favorites = favorites; }

    public Integer getProgress() { return progress; }
    public void setProgress(Integer progress) { this.progress = progress; }

    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }

    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }

    public Integer getTaskCount() { return taskCount; }
    public void setTaskCount(Integer taskCount) { this.taskCount = taskCount; }

    public Integer getCompletedTaskCount() { return completedTaskCount; }
    public void setCompletedTaskCount(Integer completedTaskCount) { this.completedTaskCount = completedTaskCount; }

    public Integer getMilestoneCount() { return milestoneCount; }
    public void setMilestoneCount(Integer milestoneCount) { this.milestoneCount = milestoneCount; }

    public Integer getCompletedMilestoneCount() { return completedMilestoneCount; }
    public void setCompletedMilestoneCount(Integer completedMilestoneCount) { this.completedMilestoneCount = completedMilestoneCount; }

    public Integer getMemberCount() { return memberCount; }
    public void setMemberCount(Integer memberCount) { this.memberCount = memberCount; }

    public String getCreateTime() { return createTime; }
    public void setCreateTime(String createTime) { this.createTime = createTime; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProjectItemDTO that = (ProjectItemDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "ProjectItemDTO{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", status=" + status +
                ", progress=" + progress +
                '}';
    }
}
