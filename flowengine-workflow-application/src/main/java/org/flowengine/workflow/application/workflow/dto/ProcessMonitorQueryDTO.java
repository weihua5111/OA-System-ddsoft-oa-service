package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 流程监控查询DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(description = "流程监控查询参数")
public class ProcessMonitorQueryDTO {
    @Schema(description = "统计日期")
    private String statDate;

    @Schema(description = "流程定义Key")
    private String procDefKey;

    @Schema(description = "流程定义名称")
    private String procDefName;

    @Schema(description = "开始日期")
    private String startDate;

    @Schema(description = "结束日期")
    private String endDate;

    @Schema(description = "统计类型: day-按日, week-按周, month-按月")
    private String statType;

    @Schema(description = "页码")
    private Integer pageNum;

    @Schema(description = "每页数量")
    private Integer pageSize;

    public ProcessMonitorQueryDTO() {
        this.pageNum = 1;
        this.pageSize = 20;
    }

    public ProcessMonitorQueryDTO(String statDate, String procDefKey, String procDefName,
                                  String startDate, String endDate, String statType,
                                  Integer pageNum, Integer pageSize) {
        this.statDate = statDate;
        this.procDefKey = procDefKey;
        this.procDefName = procDefName;
        this.startDate = startDate;
        this.endDate = endDate;
        this.statType = statType;
        this.pageNum = pageNum != null ? pageNum : 1;
        this.pageSize = pageSize != null ? Math.min(pageSize, 100) : 20;
    }

    public String getStatDate() { return statDate; }
    public void setStatDate(String statDate) { this.statDate = statDate; }
    public String getProcDefKey() { return procDefKey; }
    public void setProcDefKey(String procDefKey) { this.procDefKey = procDefKey; }
    public String getProcDefName() { return procDefName; }
    public void setProcDefName(String procDefName) { this.procDefName = procDefName; }
    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate; }
    public String getEndDate() { return endDate; }
    public void setEndDate(String endDate) { this.endDate = endDate; }
    public String getStatType() { return statType; }
    public void setStatType(String statType) { this.statType = statType; }
    public Integer getPageNum() { return pageNum; }
    public void setPageNum(Integer pageNum) { this.pageNum = pageNum; }
    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }
}
