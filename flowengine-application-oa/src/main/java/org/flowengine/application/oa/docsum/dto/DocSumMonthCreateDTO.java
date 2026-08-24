package org.flowengine.application.oa.docsum.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 月工作纪实创建DTO
 *
 * @author 陈伟华
 */
public class DocSumMonthCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID(更新时使用) */
    private String id;

    /** 年份 */
    @NotNull(message = "年份不能为空")
    private Integer year;

    /** 月份 */
    @NotNull(message = "月份不能为空")
    @Min(value = 1, message = "月份最小为1")
    @Max(value = 12, message = "月份最大为12")
    private Integer month;

    /** 月开始日期 */
    private LocalDate monthStartDate;

    /** 月结束日期 */
    private LocalDate monthEndDate;

    /** 本月完成工作 */
    private String completedWork;

    /** 下月工作计划 */
    private String nextMonthPlan;

    /** 本月问题/心得 */
    private String problems;

    /** 本月收获/成长 */
    private String gains;

    /** 工作量统计(小时) */
    private Double workHours;

    /** 完成率(%) */
    private Integer completionRate;

    /** 备注 */
    private String remarks;

    /** 是否提交(0-草稿 1-已提交) */
    private Integer status = 0;

    public DocSumMonthCreateDTO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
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

    public LocalDate getMonthStartDate() {
        return monthStartDate;
    }

    public void setMonthStartDate(LocalDate monthStartDate) {
        this.monthStartDate = monthStartDate;
    }

    public LocalDate getMonthEndDate() {
        return monthEndDate;
    }

    public void setMonthEndDate(LocalDate monthEndDate) {
        this.monthEndDate = monthEndDate;
    }

    public String getCompletedWork() {
        return completedWork;
    }

    public void setCompletedWork(String completedWork) {
        this.completedWork = completedWork;
    }

    public String getNextMonthPlan() {
        return nextMonthPlan;
    }

    public void setNextMonthPlan(String nextMonthPlan) {
        this.nextMonthPlan = nextMonthPlan;
    }

    public String getProblems() {
        return problems;
    }

    public void setProblems(String problems) {
        this.problems = problems;
    }

    public String getGains() {
        return gains;
    }

    public void setGains(String gains) {
        this.gains = gains;
    }

    public Double getWorkHours() {
        return workHours;
    }

    public void setWorkHours(Double workHours) {
        this.workHours = workHours;
    }

    public Integer getCompletionRate() {
        return completionRate;
    }

    public void setCompletionRate(Integer completionRate) {
        this.completionRate = completionRate;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DocSumMonthCreateDTO that = (DocSumMonthCreateDTO) o;
        return Objects.equals(id, that.id) &&
                Objects.equals(year, that.year) &&
                Objects.equals(month, that.month) &&
                Objects.equals(monthStartDate, that.monthStartDate) &&
                Objects.equals(monthEndDate, that.monthEndDate) &&
                Objects.equals(completedWork, that.completedWork) &&
                Objects.equals(nextMonthPlan, that.nextMonthPlan) &&
                Objects.equals(problems, that.problems) &&
                Objects.equals(gains, that.gains) &&
                Objects.equals(workHours, that.workHours) &&
                Objects.equals(completionRate, that.completionRate) &&
                Objects.equals(remarks, that.remarks) &&
                Objects.equals(status, that.status);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, year, month, monthStartDate, monthEndDate, completedWork, nextMonthPlan, problems, gains, workHours, completionRate, remarks, status);
    }

    @Override
    public String toString() {
        return "DocSumMonthCreateDTO{" +
                "id='" + id + '\'' +
                ", year=" + year +
                ", month=" + month +
                ", monthStartDate=" + monthStartDate +
                ", monthEndDate=" + monthEndDate +
                ", completedWork='" + completedWork + '\'' +
                ", nextMonthPlan='" + nextMonthPlan + '\'' +
                ", problems='" + problems + '\'' +
                ", gains='" + gains + '\'' +
                ", workHours=" + workHours +
                ", completionRate=" + completionRate +
                ", remarks='" + remarks + '\'' +
                ", status=" + status +
                '}';
    }
}
