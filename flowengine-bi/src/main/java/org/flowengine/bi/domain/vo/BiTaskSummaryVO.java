package org.flowengine.bi.domain.vo;

import java.io.Serial;
import java.io.Serializable;

/**
 * BI任务汇总视图对象
 * <p>
 * 与业务模块解耦的聚合视图，仅包含BI展示所需的字段
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class BiTaskSummaryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 任务ID */
    private Long taskId;

    /** 任务编号 */
    private String taskNo;

    /** 任务标题 */
    private String title;

    /** 任务状态: 0-待领取 1-进行中 2-已完成 3-已验收 4-已关闭 */
    private String status;

    /** 状态描述 */
    private String statusText;

    /** 任务优先级: 1-低 2-中 3-高 4-紧急 */
    private String priority;

    /** 优先级描述 */
    private String priorityText;

    /** 执行人ID */
    private Long executorId;

    /** 执行人名称 */
    private String executorName;

    /** 执行人部门ID */
    private Long executorDeptId;

    /** 执行人部门名称 */
    private String executorDeptName;

    /** 所属项目ID */
    private Long projectId;

    /** 所属项目名称 */
    private String projectName;

    /** 截止日期 */
    private String deadline;

    /** 完成日期 */
    private String finishDate;

    /** 完成率(%) */
    private Integer progress;

    /** 是否超期 */
    private Boolean overdue;

    /** 超期天数 */
    private Integer overdueDays;

    /** 创建时间 */
    private String createTime;

    /** 预计工时(小时) */
    private Double estimatedHours;

    /** 实际工时(小时) */
    private Double actualHours;

    /** 关联工作流任务ID */
    private String workflowTaskId;

    /** 排名(可选) */
    private Integer rank;

    /** 总任务数 */
    private Long totalTaskCount;

    /** 已完成任务数 */
    private Long completedCount;

    /** 超期任务数 */
    private Long overdueCount;

    // ========== Getter/Setter ==========

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public String getTaskNo() {
        return taskNo;
    }

    public void setTaskNo(String taskNo) {
        this.taskNo = taskNo;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getStatusText() {
        return statusText;
    }

    public void setStatusText(String statusText) {
        this.statusText = statusText;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public String getPriorityText() {
        return priorityText;
    }

    public void setPriorityText(String priorityText) {
        this.priorityText = priorityText;
    }

    public Long getExecutorId() {
        return executorId;
    }

    public void setExecutorId(Long executorId) {
        this.executorId = executorId;
    }

    public String getExecutorName() {
        return executorName;
    }

    public void setExecutorName(String executorName) {
        this.executorName = executorName;
    }

    public Long getExecutorDeptId() {
        return executorDeptId;
    }

    public void setExecutorDeptId(Long executorDeptId) {
        this.executorDeptId = executorDeptId;
    }

    public String getExecutorDeptName() {
        return executorDeptName;
    }

    public void setExecutorDeptName(String executorDeptName) {
        this.executorDeptName = executorDeptName;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public String getDeadline() {
        return deadline;
    }

    public void setDeadline(String deadline) {
        this.deadline = deadline;
    }

    public String getFinishDate() {
        return finishDate;
    }

    public void setFinishDate(String finishDate) {
        this.finishDate = finishDate;
    }

    public Integer getProgress() {
        return progress;
    }

    public void setProgress(Integer progress) {
        this.progress = progress;
    }

    public Boolean getOverdue() {
        return overdue;
    }

    public void setOverdue(Boolean overdue) {
        this.overdue = overdue;
    }

    public Integer getOverdueDays() {
        return overdueDays;
    }

    public void setOverdueDays(Integer overdueDays) {
        this.overdueDays = overdueDays;
    }

    public String getCreateTime() {
        return createTime;
    }

    public void setCreateTime(String createTime) {
        this.createTime = createTime;
    }

    public Double getEstimatedHours() {
        return estimatedHours;
    }

    public void setEstimatedHours(Double estimatedHours) {
        this.estimatedHours = estimatedHours;
    }

    public Double getActualHours() {
        return actualHours;
    }

    public void setActualHours(Double actualHours) {
        this.actualHours = actualHours;
    }

    public String getWorkflowTaskId() {
        return workflowTaskId;
    }

    public void setWorkflowTaskId(String workflowTaskId) {
        this.workflowTaskId = workflowTaskId;
    }

    public Integer getRank() {
        return rank;
    }

    public void setRank(Integer rank) {
        this.rank = rank;
    }

    public Long getTotalTaskCount() {
        return totalTaskCount;
    }

    public void setTotalTaskCount(Long totalTaskCount) {
        this.totalTaskCount = totalTaskCount;
    }

    public Long getCompletedCount() {
        return completedCount;
    }

    public void setCompletedCount(Long completedCount) {
        this.completedCount = completedCount;
    }

    public Long getOverdueCount() {
        return overdueCount;
    }

    public void setOverdueCount(Long overdueCount) {
        this.overdueCount = overdueCount;
    }
}