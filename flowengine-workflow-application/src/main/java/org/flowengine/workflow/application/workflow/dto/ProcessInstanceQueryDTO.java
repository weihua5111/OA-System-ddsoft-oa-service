package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 流程实例查询DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(description = "流程实例查询参数")
public class ProcessInstanceQueryDTO {
    @Schema(description = "实例ID")
    private String instId;

    @Schema(description = "流程定义Key")
    private String procKey;

    @Schema(description = "流程定义名称")
    private String procName;

    @Schema(description = "流程名称(兼容字段)")
    private String name;

    @Schema(description = "流程编号(兼容字段)")
    private String sn;

    @Schema(description = "流程分类/定义ID(兼容字段，映射procId)")
    private String categoryId;

    @Schema(description = "发起人")
    private String starter;

    @Schema(description = "流程状态: 0-已撤回, 1-进行中, 2-已完成, 3-已挂起")
    private Integer status;

    @Schema(description = "紧急程度")
    private String urgency;

    @Schema(description = "业务Key")
    private String businessKey;

    @Schema(description = "业务类型")
    private String businessType;

    @Schema(description = "开始时间起")
    private String startTimeStart;

    @Schema(description = "开始时间止")
    private String startTimeEnd;

    @Schema(description = "页码")
    private Integer pageNum;

    @Schema(description = "每页数量")
    private Integer pageSize;

    public ProcessInstanceQueryDTO() {
        this.pageNum = 1;
        this.pageSize = 20;
    }

    public ProcessInstanceQueryDTO(String instId, String procKey, String procName, String starter,
                                   Integer status, String urgency, String businessKey, String businessType,
                                   String startTimeStart, String startTimeEnd, Integer pageNum, Integer pageSize) {
        this.instId = instId;
        this.procKey = procKey;
        this.procName = procName;
        this.starter = starter;
        this.status = status;
        this.urgency = urgency;
        this.businessKey = businessKey;
        this.businessType = businessType;
        this.startTimeStart = startTimeStart;
        this.startTimeEnd = startTimeEnd;
        this.pageNum = pageNum != null ? pageNum : 1;
        this.pageSize = pageSize != null ? Math.min(pageSize, 100) : 20;
    }

    public String getInstId() { return instId; }
    public void setInstId(String instId) { this.instId = instId; }
    public String getProcKey() { return procKey; }
    public void setProcKey(String procKey) { this.procKey = procKey; }
    public String getProcName() { return procName; }
    public void setProcName(String procName) { this.procName = procName; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSn() { return sn; }
    public void setSn(String sn) { this.sn = sn; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getStarter() { return starter; }
    public void setStarter(String starter) { this.starter = starter; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public String getUrgency() { return urgency; }
    public void setUrgency(String urgency) { this.urgency = urgency; }
    public String getBusinessKey() { return businessKey; }
    public void setBusinessKey(String businessKey) { this.businessKey = businessKey; }
    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public String getStartTimeStart() { return startTimeStart; }
    public void setStartTimeStart(String startTimeStart) { this.startTimeStart = startTimeStart; }
    public String getStartTimeEnd() { return startTimeEnd; }
    public void setStartTimeEnd(String startTimeEnd) { this.startTimeEnd = startTimeEnd; }
    public Integer getPageNum() { return pageNum; }
    public void setPageNum(Integer pageNum) { this.pageNum = pageNum; }
    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }
}
