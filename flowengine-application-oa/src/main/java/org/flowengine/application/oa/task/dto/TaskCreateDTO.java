package org.flowengine.application.oa.task.dto;

import jakarta.validation.constraints.NotBlank;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 任务创建DTO
 */
public class TaskCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 任务ID（更新时使用） */
    private String id;

    /** 任务编号 */
    private String taskNo;

    /** 任务标题 */
    @NotBlank(message = "任务标题不能为空")
    private String title;

    /** 备注说明 */
    private String comment;

    /** 备忘说明 */
    private String memo;

    /** 优先级(1-5) */
    private Integer priority;

    /** 紧急程度 */
    private String emergenry;

    /** 类型 */
    private String type;

    /** 预计工时 */
    private Double workHour;

    /** 开始日期 */
    private String startDate;

    /** 截止日期 */
    private String deadline;

    /** 执行人ID */
    private String executorId;

    /** 负责人ID */
    private String operatorId;

    /** 项目ID */
    private String projectId;

    /** 项目阶段ID */
    private String projectStageId;

    /** 父任务ID */
    private String parentId;

    /** 节点ID */
    private String nodeId;

    /** 标签 */
    private String label;

    /** 颜色 */
    private String color;

    /** 是否评论通知 */
    private Boolean commentType;

    /** 是否是任务 */
    private Boolean isTask;

    /** 标题标签 */
    private String titleLable;

    /** 备注标签 */
    private String commentLable;

    /** 提醒人ID列表 */
    private List<String> atUsers;

    /** 内容URL */
    private String contentUrl;

    /** APP内容URL */
    private String appContentUrl;

    /** 附件列表 */
    private List<FileDTO> dataFileList;

    /** 团队成员 */
    private List<TaskWorkerDTO> oaTaskTeamWorkerList;

    /** 子任务目标 */
    private List<TaskTargetDTO> oaTaskTargetList;

    public TaskCreateDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTaskNo() { return taskNo; }
    public void setTaskNo(String taskNo) { this.taskNo = taskNo; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }

    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }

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

    public String getExecutorId() { return executorId; }
    public void setExecutorId(String executorId) { this.executorId = executorId; }

    public String getOperatorId() { return operatorId; }
    public void setOperatorId(String operatorId) { this.operatorId = operatorId; }

    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }

    public String getProjectStageId() { return projectStageId; }
    public void setProjectStageId(String projectStageId) { this.projectStageId = projectStageId; }

    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }

    public String getNodeId() { return nodeId; }
    public void setNodeId(String nodeId) { this.nodeId = nodeId; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public Boolean getCommentType() { return commentType; }
    public void setCommentType(Boolean commentType) { this.commentType = commentType; }

    public Boolean getIsTask() { return isTask; }
    public void setIsTask(Boolean isTask) { this.isTask = isTask; }

    public String getTitleLable() { return titleLable; }
    public void setTitleLable(String titleLable) { this.titleLable = titleLable; }

    public String getCommentLable() { return commentLable; }
    public void setCommentLable(String commentLable) { this.commentLable = commentLable; }

    public List<String> getAtUsers() { return atUsers; }
    public void setAtUsers(List<String> atUsers) { this.atUsers = atUsers; }

    public String getContentUrl() { return contentUrl; }
    public void setContentUrl(String contentUrl) { this.contentUrl = contentUrl; }

    public String getAppContentUrl() { return appContentUrl; }
    public void setAppContentUrl(String appContentUrl) { this.appContentUrl = appContentUrl; }

    public List<FileDTO> getDataFileList() { return dataFileList; }
    public void setDataFileList(List<FileDTO> dataFileList) { this.dataFileList = dataFileList; }

    public List<TaskWorkerDTO> getOaTaskTeamWorkerList() { return oaTaskTeamWorkerList; }
    public void setOaTaskTeamWorkerList(List<TaskWorkerDTO> oaTaskTeamWorkerList) { this.oaTaskTeamWorkerList = oaTaskTeamWorkerList; }

    public List<TaskTargetDTO> getOaTaskTargetList() { return oaTaskTargetList; }
    public void setOaTaskTargetList(List<TaskTargetDTO> oaTaskTargetList) { this.oaTaskTargetList = oaTaskTargetList; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskCreateDTO that = (TaskCreateDTO) o;
        return Objects.equals(id, that.id) && Objects.equals(title, that.title);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, title);
    }

    @Override
    public String toString() {
        return "TaskCreateDTO{" +
                "id='" + id + '\'' +
                ", title='" + title + '\'' +
                ", priority=" + priority +
                ", type='" + type + '\'' +
                '}';
    }

    /**
     * 任务成员DTO
     */
    public static class TaskWorkerDTO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String id;
        private Integer type;
        private TaskMemberDTO teamWorker;

        public TaskWorkerDTO() {}

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }

        public Integer getType() { return type; }
        public void setType(Integer type) { this.type = type; }

        public TaskMemberDTO getTeamWorker() { return teamWorker; }
        public void setTeamWorker(TaskMemberDTO teamWorker) { this.teamWorker = teamWorker; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            TaskWorkerDTO that = (TaskWorkerDTO) o;
            return Objects.equals(id, that.id) && Objects.equals(type, that.type);
        }

        @Override
        public int hashCode() { return Objects.hash(id, type); }

        @Override
        public String toString() { return "TaskWorkerDTO{id='" + id + "', type=" + type + '}'; }
    }

    /**
     * 任务成员信息DTO
     */
    public static class TaskMemberDTO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String id;
        private String name;
        private String photo;

        public TaskMemberDTO() {}

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public String getPhoto() { return photo; }
        public void setPhoto(String photo) { this.photo = photo; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            TaskMemberDTO that = (TaskMemberDTO) o;
            return Objects.equals(id, that.id);
        }

        @Override
        public int hashCode() { return Objects.hash(id); }

        @Override
        public String toString() { return "TaskMemberDTO{id='" + id + "', name='" + name + "'}"; }
    }

    /**
     * 任务目标DTO
     */
    public static class TaskTargetDTO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String id;
        private String target;
        private String stageName;

        public TaskTargetDTO() {}

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }

        public String getTarget() { return target; }
        public void setTarget(String target) { this.target = target; }

        public String getStageName() { return stageName; }
        public void setStageName(String stageName) { this.stageName = stageName; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            TaskTargetDTO that = (TaskTargetDTO) o;
            return Objects.equals(id, that.id);
        }

        @Override
        public int hashCode() { return Objects.hash(id); }

        @Override
        public String toString() { return "TaskTargetDTO{id='" + id + "', target='" + target + "'}"; }
    }

    /**
     * 文件DTO
     */
    public static class FileDTO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String id;
        private String fileName;
        private String filePath;

        public FileDTO() {}

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }

        public String getFileName() { return fileName; }
        public void setFileName(String fileName) { this.fileName = fileName; }

        public String getFilePath() { return filePath; }
        public void setFilePath(String filePath) { this.filePath = filePath; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            FileDTO that = (FileDTO) o;
            return Objects.equals(id, that.id);
        }

        @Override
        public int hashCode() { return Objects.hash(id); }

        @Override
        public String toString() { return "FileDTO{id='" + id + "', fileName='" + fileName + "'}"; }
    }
}
