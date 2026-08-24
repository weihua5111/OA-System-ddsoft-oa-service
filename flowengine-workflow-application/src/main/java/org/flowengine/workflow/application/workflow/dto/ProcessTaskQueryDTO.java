package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * 流程任务查询DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(description = "流程任务查询参数")
public class ProcessTaskQueryDTO {
    @Schema(description = "任务ID")
    private String taskId;

    @Schema(description = "流程定义Key")
    private String procDefKey;

    @Schema(description = "流程实例ID")
    private String procInstId;

    @Schema(description = "办理人用户ID")
    private String assignee;

    @Schema(description = "任务状态: 0-未签收, 1-已签收, 2-已完成")
    private Integer status;

    @Schema(description = "任务类型")
    private String taskType;

    @Schema(description = "优先级别")
    private String priority;

    @Schema(description = "业务Key")
    private String businessKey;

    @Schema(description = "业务类型")
    private String businessType;

    @Schema(description = "是否待办任务")
    private Boolean isTodo;

    @Schema(description = "是否已办任务")
    private Boolean isDone;

    @Schema(description = "是否抄送任务")
    private Boolean isCC;

    @Schema(description = "页码")
    private Integer pageNum;

    @Schema(description = "每页数量")
    private Integer pageSize;

    public ProcessTaskQueryDTO() {
        this.pageNum = 1;
        this.pageSize = 20;
    }

    public ProcessTaskQueryDTO(String taskId, String procDefKey, String procInstId, String assignee,
                               Integer status, String taskType, String priority, String businessKey,
                               String businessType, Boolean isTodo, Boolean isDone, Boolean isCC,
                               Integer pageNum, Integer pageSize) {
        this.taskId = taskId;
        this.procDefKey = procDefKey;
        this.procInstId = procInstId;
        this.assignee = assignee;
        this.status = status;
        this.taskType = taskType;
        this.priority = priority;
        this.businessKey = businessKey;
        this.businessType = businessType;
        this.isTodo = isTodo;
        this.isDone = isDone;
        this.isCC = isCC;
        this.pageNum = pageNum != null ? pageNum : 1;
        this.pageSize = pageSize != null ? Math.min(pageSize, 100) : 20;
    }

    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }
    public String getProcDefKey() { return procDefKey; }
    public void setProcDefKey(String procDefKey) { this.procDefKey = procDefKey; }
    public String getProcInstId() { return procInstId; }
    public void setProcInstId(String procInstId) { this.procInstId = procInstId; }
    public String getAssignee() { return assignee; }
    public void setAssignee(String assignee) { this.assignee = assignee; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public String getTaskType() { return taskType; }
    public void setTaskType(String taskType) { this.taskType = taskType; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getBusinessKey() { return businessKey; }
    public void setBusinessKey(String businessKey) { this.businessKey = businessKey; }
    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public Boolean getIsTodo() { return isTodo; }
    public void setIsTodo(Boolean isTodo) { this.isTodo = isTodo; }
    public Boolean getIsDone() { return isDone; }
    public void setIsDone(Boolean isDone) { this.isDone = isDone; }
    public Boolean getIsCC() { return isCC; }
    public void setIsCC(Boolean isCC) { this.isCC = isCC; }
    public Integer getPageNum() { return pageNum; }
    public void setPageNum(Integer pageNum) { this.pageNum = pageNum; }
    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }
}
