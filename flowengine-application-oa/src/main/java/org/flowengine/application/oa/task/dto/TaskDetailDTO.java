package org.flowengine.application.oa.task.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 任务详情DTO
 */
public class TaskDetailDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String taskNo;
    private String title;
    private String titleLable;
    private String comment;
    private String commentLable;
    private String memo;
    private Integer status;
    private Integer priority;
    private String emergenry;
    private String type;
    private Double workHour;
    private String startDate;
    private String deadline;
    private String finishDate;
    private String label;
    private String color;
    private Boolean commentType;
    private Boolean isTask;
    private String readFlag;
    private String favorites;
    private String dingyue;
    private String createBy;
    private String createDate;
    private String createTime;
    private String updateBy;
    private String updateTime;

    private TaskMemberDTO executor;
    private TaskMemberDTO operator;
    private TaskParentDTO parent;
    private TaskProjectDTO project;
    private TaskProjectStageDTO projectStage;
    private TaskWorkNodeDTO workNode;
    private List<TaskWorkerDTO> oaTaskTeamWorkerList;
    private List<TaskTargetDTO> oaTaskTargetList;
    private List<FileDTO> dataFileList;
    private List<TaskLogDTO> oaLogList;

    public TaskDetailDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTaskNo() { return taskNo; }
    public void setTaskNo(String taskNo) { this.taskNo = taskNo; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getTitleLable() { return titleLable; }
    public void setTitleLable(String titleLable) { this.titleLable = titleLable; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }

    public String getCommentLable() { return commentLable; }
    public void setCommentLable(String commentLable) { this.commentLable = commentLable; }

    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }

    public String getEmergenry() { return emergenry; }
    public void setEmergenry(String emergenry) { this.emergenry = emergenry; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public Double getWorkHour() { return workHour; }
    public void setWorkHour(Double workHour) { this.workHour = workHour; }

    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate; }

    public String getDeadline() { return deadline; }
    public void setDeadline(String deadline) { this.deadline = deadline; }

    public String getFinishDate() { return finishDate; }
    public void setFinishDate(String finishDate) { this.finishDate = finishDate; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public Boolean getCommentType() { return commentType; }
    public void setCommentType(Boolean commentType) { this.commentType = commentType; }

    public Boolean getIsTask() { return isTask; }
    public void setIsTask(Boolean isTask) { this.isTask = isTask; }

    public String getReadFlag() { return readFlag; }
    public void setReadFlag(String readFlag) { this.readFlag = readFlag; }

    public String getFavorites() { return favorites; }
    public void setFavorites(String favorites) { this.favorites = favorites; }

    public String getDingyue() { return dingyue; }
    public void setDingyue(String dingyue) { this.dingyue = dingyue; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public String getCreateDate() { return createDate; }
    public void setCreateDate(String createDate) { this.createDate = createDate; }

    public String getCreateTime() { return createTime; }
    public void setCreateTime(String createTime) { this.createTime = createTime; }

    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

    public String getUpdateTime() { return updateTime; }
    public void setUpdateTime(String updateTime) { this.updateTime = updateTime; }

    public TaskMemberDTO getExecutor() { return executor; }
    public void setExecutor(TaskMemberDTO executor) { this.executor = executor; }

    public TaskMemberDTO getOperator() { return operator; }
    public void setOperator(TaskMemberDTO operator) { this.operator = operator; }

    public TaskParentDTO getParent() { return parent; }
    public void setParent(TaskParentDTO parent) { this.parent = parent; }

    public TaskProjectDTO getProject() { return project; }
    public void setProject(TaskProjectDTO project) { this.project = project; }

    public TaskProjectStageDTO getProjectStage() { return projectStage; }
    public void setProjectStage(TaskProjectStageDTO projectStage) { this.projectStage = projectStage; }

    public TaskWorkNodeDTO getWorkNode() { return workNode; }
    public void setWorkNode(TaskWorkNodeDTO workNode) { this.workNode = workNode; }

    public List<TaskWorkerDTO> getOaTaskTeamWorkerList() { return oaTaskTeamWorkerList; }
    public void setOaTaskTeamWorkerList(List<TaskWorkerDTO> oaTaskTeamWorkerList) { this.oaTaskTeamWorkerList = oaTaskTeamWorkerList; }

    public List<TaskTargetDTO> getOaTaskTargetList() { return oaTaskTargetList; }
    public void setOaTaskTargetList(List<TaskTargetDTO> oaTaskTargetList) { this.oaTaskTargetList = oaTaskTargetList; }

    public List<FileDTO> getDataFileList() { return dataFileList; }
    public void setDataFileList(List<FileDTO> dataFileList) { this.dataFileList = dataFileList; }

    public List<TaskLogDTO> getOaLogList() { return oaLogList; }
    public void setOaLogList(List<TaskLogDTO> oaLogList) { this.oaLogList = oaLogList; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskDetailDTO that = (TaskDetailDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "TaskDetailDTO{" +
                "id='" + id + '\'' +
                ", title='" + title + '\'' +
                ", status=" + status +
                '}';
    }
}
