package org.flowengine.application.oa.docsum.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 周工作纪实创建DTO
 *
 * @author 陈伟华
 */
public class DocSumWeekCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID(更新时使用) */
    private String id;

    /** 年份 */
    @NotNull(message = "年份不能为空")
    private Integer year;

    /** 周次 */
    @NotNull(message = "周次不能为空")
    @Min(value = 1, message = "周次最小为1")
    @Max(value = 52, message = "周次最大为52")
    private Integer week;

    /** 周开始日期 */
    private LocalDate weekStartDate;

    /** 周结束日期 */
    private LocalDate weekEndDate;

    /** 本周完成工作 */
    private String completedWork;

    /** 下周工作计划 */
    private String nextWeekPlan;

    /** 本周问题/心得 */
    private String problems;

    /** 本周收获 */
    private String gains;

    /** 备注 */
    private String remarks;

    /** 是否提交(0-草稿 1-已提交) */
    private Integer status = 0;

    public DocSumWeekCreateDTO() {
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

    public Integer getWeek() {
        return week;
    }

    public void setWeek(Integer week) {
        this.week = week;
    }

    public LocalDate getWeekStartDate() {
        return weekStartDate;
    }

    public void setWeekStartDate(LocalDate weekStartDate) {
        this.weekStartDate = weekStartDate;
    }

    public LocalDate getWeekEndDate() {
        return weekEndDate;
    }

    public void setWeekEndDate(LocalDate weekEndDate) {
        this.weekEndDate = weekEndDate;
    }

    public String getCompletedWork() {
        return completedWork;
    }

    public void setCompletedWork(String completedWork) {
        this.completedWork = completedWork;
    }

    public String getNextWeekPlan() {
        return nextWeekPlan;
    }

    public void setNextWeekPlan(String nextWeekPlan) {
        this.nextWeekPlan = nextWeekPlan;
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
        DocSumWeekCreateDTO that = (DocSumWeekCreateDTO) o;
        return Objects.equals(id, that.id) &&
                Objects.equals(year, that.year) &&
                Objects.equals(week, that.week) &&
                Objects.equals(weekStartDate, that.weekStartDate) &&
                Objects.equals(weekEndDate, that.weekEndDate) &&
                Objects.equals(completedWork, that.completedWork) &&
                Objects.equals(nextWeekPlan, that.nextWeekPlan) &&
                Objects.equals(problems, that.problems) &&
                Objects.equals(gains, that.gains) &&
                Objects.equals(remarks, that.remarks) &&
                Objects.equals(status, that.status);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, year, week, weekStartDate, weekEndDate, completedWork, nextWeekPlan, problems, gains, remarks, status);
    }

    @Override
    public String toString() {
        return "DocSumWeekCreateDTO{" +
                "id='" + id + '\'' +
                ", year=" + year +
                ", week=" + week +
                ", weekStartDate=" + weekStartDate +
                ", weekEndDate=" + weekEndDate +
                ", completedWork='" + completedWork + '\'' +
                ", nextWeekPlan='" + nextWeekPlan + '\'' +
                ", problems='" + problems + '\'' +
                ", gains='" + gains + '\'' +
                ", remarks='" + remarks + '\'' +
                ", status=" + status +
                '}';
    }
}
