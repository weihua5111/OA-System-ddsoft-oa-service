package org.flowengine.oaproject.task.application.dto;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA任务视图对象
 * <p>从 OaTaskPO 转换而来，暴露给 Controller/API 层使用。
 * <p>仅包含展示所需字段，不暴露内部持久化细节。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class OaTaskVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String taskNo;
    private String title;
    private String comment;
    private String memo;
    private Integer status;
    private String statusName;
    private Integer priority;
    private String emergenry;
    private String emergenryName;
    private String type;
    private String typeName;
    private Integer workHour;
    private LocalDateTime startDate;
    private LocalDateTime deadline;
    private String color;
    private String label;
    private Integer commentType;
    private Integer isTask;
    private String readFlag;
    private Long executorId;
    private String executorName;
    private String executorPhoto;
    private Long operatorId;
    private String operatorName;
    private Long parentId;
    private Long projectId;
    private String projectName;
    private Long projectStageId;
    private String projectStageName;
    private Long nodeId;
    private String nodeName;
    private String contentUrl;
    private String appContentUrl;
    private LocalDateTime finishDate;
    private Long finishUserId;
    private String finishUserName;
    private Integer progress;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private Long tenantId;

    public OaTaskVO() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTaskNo() { return taskNo; }
    public void setTaskNo(String taskNo) { this.taskNo = taskNo; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public String getStatusName() { return statusName; }
    public void setStatusName(String statusName) { this.statusName = statusName; }
    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }
    public String getEmergenry() { return emergenry; }
    public void setEmergenry(String emergenry) { this.emergenry = emergenry; }
    public String getEmergenryName() { return emergenryName; }
    public void setEmergenryName(String emergenryName) { this.emergenryName = emergenryName; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getTypeName() { return typeName; }
    public void setTypeName(String typeName) { this.typeName = typeName; }
    public Integer getWorkHour() { return workHour; }
    public void setWorkHour(Integer workHour) { this.workHour = workHour; }
    public LocalDateTime getStartDate() { return startDate; }
    public void setStartDate(LocalDateTime startDate) { this.startDate = startDate; }
    public LocalDateTime getDeadline() { return deadline; }
    public void setDeadline(LocalDateTime deadline) { this.deadline = deadline; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public Integer getCommentType() { return commentType; }
    public void setCommentType(Integer commentType) { this.commentType = commentType; }
    public Integer getIsTask() { return isTask; }
    public void setIsTask(Integer isTask) { this.isTask = isTask; }
    public String getReadFlag() { return readFlag; }
    public void setReadFlag(String readFlag) { this.readFlag = readFlag; }
    public Long getExecutorId() { return executorId; }
    public void setExecutorId(Long executorId) { this.executorId = executorId; }
    public String getExecutorName() { return executorName; }
    public void setExecutorName(String executorName) { this.executorName = executorName; }
    public String getExecutorPhoto() { return executorPhoto; }
    public void setExecutorPhoto(String executorPhoto) { this.executorPhoto = executorPhoto; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public String getOperatorName() { return operatorName; }
    public void setOperatorName(String operatorName) { this.operatorName = operatorName; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    public Long getProjectStageId() { return projectStageId; }
    public void setProjectStageId(Long projectStageId) { this.projectStageId = projectStageId; }
    public String getProjectStageName() { return projectStageName; }
    public void setProjectStageName(String projectStageName) { this.projectStageName = projectStageName; }
    public Long getNodeId() { return nodeId; }
    public void setNodeId(Long nodeId) { this.nodeId = nodeId; }
    public String getNodeName() { return nodeName; }
    public void setNodeName(String nodeName) { this.nodeName = nodeName; }
    public String getContentUrl() { return contentUrl; }
    public void setContentUrl(String contentUrl) { this.contentUrl = contentUrl; }
    public String getAppContentUrl() { return appContentUrl; }
    public void setAppContentUrl(String appContentUrl) { this.appContentUrl = appContentUrl; }
    public LocalDateTime getFinishDate() { return finishDate; }
    public void setFinishDate(LocalDateTime finishDate) { this.finishDate = finishDate; }
    public Long getFinishUserId() { return finishUserId; }
    public void setFinishUserId(Long finishUserId) { this.finishUserId = finishUserId; }
    public String getFinishUserName() { return finishUserName; }
    public void setFinishUserName(String finishUserName) { this.finishUserName = finishUserName; }
    public Integer getProgress() { return progress; }
    public void setProgress(Integer progress) { this.progress = progress; }
    public Long getCreateBy() { return createBy; }
    public void setCreateBy(Long createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public Long getUpdateBy() { return updateBy; }
    public void setUpdateBy(Long updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
}
