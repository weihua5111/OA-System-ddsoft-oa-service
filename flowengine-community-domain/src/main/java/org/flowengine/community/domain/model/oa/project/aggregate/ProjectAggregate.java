package org.flowengine.community.domain.model.oa.project.aggregate;

import org.flowengine.community.domain.model.oa.project.value.PanelType;
import org.flowengine.community.domain.model.oa.project.value.ProjectStatusEnum;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 项目聚合根
 */
public class ProjectAggregate {

    private String id;
    private String projectName;
    private String projectNo;
    private String description;
    private String ownerId;
    private String ownerName;
    private ProjectStatusEnum status;
    private PanelType defaultPanel;
    private LocalDate startDate;
    private LocalDate endDate;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;

    public ProjectAggregate() {
    }

    public ProjectAggregate(String id) {
        this.id = id;
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    public String getProjectNo() { return projectNo; }
    public void setProjectNo(String projectNo) { this.projectNo = projectNo; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getOwnerId() { return ownerId; }
    public void setOwnerId(String ownerId) { this.ownerId = ownerId; }
    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }
    public ProjectStatusEnum getStatus() { return status; }
    public void setStatus(ProjectStatusEnum status) { this.status = status; }
    public PanelType getDefaultPanel() { return defaultPanel; }
    public void setDefaultPanel(PanelType defaultPanel) { this.defaultPanel = defaultPanel; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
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
