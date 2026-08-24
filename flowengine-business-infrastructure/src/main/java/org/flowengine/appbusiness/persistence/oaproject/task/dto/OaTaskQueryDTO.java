package org.flowengine.appbusiness.persistence.oaproject.task.dto;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA任务查询DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class OaTaskQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String keyword;
    private Integer status;
    private Integer priority;
    private String emergenry;
    private String type;
    private Long executorId;
    private String createBy;
    private Long projectId;
    private Long projectStageId;
    private Long parentId;
    private Boolean isChild;
    private Boolean overdue;
    private LocalDateTime startTimeFrom;
    private LocalDateTime startTimeTo;
    private LocalDateTime deadlineFrom;
    private LocalDateTime deadlineTo;
    private LocalDateTime createTimeFrom;
    private LocalDateTime createTimeTo;
    private String label;
    private Long tenantId;
    private Integer pageNo;
    private Integer pageSize;
    private String orderBy;
    private String sortDirection;

    public OaTaskQueryDTO() {}

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }
    public String getEmergenry() { return emergenry; }
    public void setEmergenry(String emergenry) { this.emergenry = emergenry; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public Long getExecutorId() { return executorId; }
    public void setExecutorId(Long executorId) { this.executorId = executorId; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getProjectStageId() { return projectStageId; }
    public void setProjectStageId(Long projectStageId) { this.projectStageId = projectStageId; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public Boolean getIsChild() { return isChild; }
    public void setIsChild(Boolean isChild) { this.isChild = isChild; }
    public Boolean getOverdue() { return overdue; }
    public void setOverdue(Boolean overdue) { this.overdue = overdue; }
    public LocalDateTime getStartTimeFrom() { return startTimeFrom; }
    public void setStartTimeFrom(LocalDateTime startTimeFrom) { this.startTimeFrom = startTimeFrom; }
    public LocalDateTime getStartTimeTo() { return startTimeTo; }
    public void setStartTimeTo(LocalDateTime startTimeTo) { this.startTimeTo = startTimeTo; }
    public LocalDateTime getDeadlineFrom() { return deadlineFrom; }
    public void setDeadlineFrom(LocalDateTime deadlineFrom) { this.deadlineFrom = deadlineFrom; }
    public LocalDateTime getDeadlineTo() { return deadlineTo; }
    public void setDeadlineTo(LocalDateTime deadlineTo) { this.deadlineTo = deadlineTo; }
    public LocalDateTime getCreateTimeFrom() { return createTimeFrom; }
    public void setCreateTimeFrom(LocalDateTime createTimeFrom) { this.createTimeFrom = createTimeFrom; }
    public LocalDateTime getCreateTimeTo() { return createTimeTo; }
    public void setCreateTimeTo(LocalDateTime createTimeTo) { this.createTimeTo = createTimeTo; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Integer getPageNo() { return pageNo; }
    public void setPageNo(Integer pageNo) { this.pageNo = pageNo; }
    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }
    public String getOrderBy() { return orderBy; }
    public void setOrderBy(String orderBy) { this.orderBy = orderBy; }
    public String getSortDirection() { return sortDirection; }
    public void setSortDirection(String sortDirection) { this.sortDirection = sortDirection; }
}
