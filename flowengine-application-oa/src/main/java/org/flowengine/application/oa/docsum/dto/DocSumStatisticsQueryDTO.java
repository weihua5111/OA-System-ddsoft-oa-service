package org.flowengine.application.oa.docsum.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 工作纪实统计查询DTO
 *
 * @author 陈伟华
 */
public class DocSumStatisticsQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户ID */
    private Long userId;

    /** 部门ID */
    private Long deptId;

    /** 开始日期(yyyy-MM-dd) */
    private String startDate;

    /** 结束日期(yyyy-MM-dd) */
    private String endDate;

    /** 年份 */
    private Integer year;

    /** 月份(1-12) */
    private Integer month;

    /** 季度(1-4) */
    private Integer quarter;

    public DocSumStatisticsQueryDTO() {
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getDeptId() {
        return deptId;
    }

    public void setDeptId(Long deptId) {
        this.deptId = deptId;
    }

    public String getStartDate() {
        return startDate;
    }

    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }

    public String getEndDate() {
        return endDate;
    }

    public void setEndDate(String endDate) {
        this.endDate = endDate;
    }

    public Integer getYear() {
        return year;
    }

    public void setYear(Integer year) {
        this.year = year;
    }

    public Integer getMonth() {
        return month;
    }

    public void setMonth(Integer month) {
        this.month = month;
    }

    public Integer getQuarter() {
        return quarter;
    }

    public void setQuarter(Integer quarter) {
        this.quarter = quarter;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DocSumStatisticsQueryDTO that = (DocSumStatisticsQueryDTO) o;
        return Objects.equals(userId, that.userId) &&
                Objects.equals(deptId, that.deptId) &&
                Objects.equals(startDate, that.startDate) &&
                Objects.equals(endDate, that.endDate) &&
                Objects.equals(year, that.year) &&
                Objects.equals(month, that.month) &&
                Objects.equals(quarter, that.quarter);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, deptId, startDate, endDate, year, month, quarter);
    }

    @Override
    public String toString() {
        return "DocSumStatisticsQueryDTO{" +
                "userId=" + userId +
                ", deptId=" + deptId +
                ", startDate='" + startDate + '\'' +
                ", endDate='" + endDate + '\'' +
                ", year=" + year +
                ", month=" + month +
                ", quarter=" + quarter +
                '}';
    }
}
