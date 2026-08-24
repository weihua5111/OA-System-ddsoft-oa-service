package org.flowengine.admin.facade.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

/**
 * 工资单查询DTO
 *
 * @author ChenWeihua
 */
@Schema(description = "工资单查询条件")
public class WageQueryDTO {

    @Schema(description = "关键字（标题/工资单号)")
    private String keyword;

    @Schema(description = "工资月份")
    private LocalDate wageMonth;

    @Schema(description = "状态: 0-草稿 1-已发布")
    private String status;

    @Schema(description = "页码")
    private Integer pageNo;

    @Schema(description = "每页条数")
    private Integer pageSize;

    public WageQueryDTO() {
        this.pageNo = 1;
        this.pageSize = 20;
    }

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }

    public LocalDate getWageMonth() { return wageMonth; }
    public void setWageMonth(LocalDate wageMonth) { this.wageMonth = wageMonth; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getPageNo() { return pageNo; }
    public void setPageNo(Integer pageNo) { this.pageNo = pageNo != null ? pageNo : 1; }

    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize != null ? pageSize : 20; }
}