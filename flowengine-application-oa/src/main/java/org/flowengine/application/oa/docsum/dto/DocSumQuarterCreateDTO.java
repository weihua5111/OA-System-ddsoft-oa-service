package org.flowengine.application.oa.docsum.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 季度工作纪实创建DTO
 *
 * @author 陈伟华
 */
public class DocSumQuarterCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID(更新时使用) */
    private String id;

    /** 年份 */
    @NotNull(message = "年份不能为空")
    private Integer year;

    /** 季度 */
    @NotNull(message = "季度不能为空")
    @Min(value = 1, message = "季度最小为1")
    @Max(value = 4, message = "季度最大为4")
    private Integer quarter;

    /** 季度开始日期 */
    private LocalDate quarterStartDate;

    /** 季度结束日期 */
    private LocalDate quarterEndDate;

    /** 本季度完成工作 */
    private String completedWork;

    /** 下季度工作计划 */
    private String nextQuarterPlan;

    /** 本季度问题/心得 */
    private String problems;

    /** 本季度收获/成长 */
    private String gains;

    /** 本季度成果/业绩 */
    private String achievements;

    /** 工作量统计(小时) */
    private Double workHours;

    /** 完成率(%) */
    private Integer completionRate;

    /** 自我评价 */
    private String selfEvaluation;

    /** 备注 */
    private String remarks;

    /** 是否提交(0-草稿 1-已提交) */
    private Integer status = 0;

    public DocSumQuarterCreateDTO() {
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

    public Integer getQuarter() {
        return quarter;
    }

    public void setQuarter(Integer quarter) {
        this.quarter = quarter;
    }

    public LocalDate getQuarterStartDate() {
        return quarterStartDate;
    }

    public void setQuarterStartDate(LocalDate quarterStartDate) {
        this.quarterStartDate = quarterStartDate;
    }

    public LocalDate getQuarterEndDate() {
        return quarterEndDate;
    }

    public void setQuarterEndDate(LocalDate quarterEndDate) {
        this.quarterEndDate = quarterEndDate;
    }

    public String getCompletedWork() {
        return completedWork;
    }

    public void setCompletedWork(String completedWork) {
        this.completedWork = completedWork;
    }

    public String getNextQuarterPlan() {
        return nextQuarterPlan;
    }

    public void setNextQuarterPlan(String nextQuarterPlan) {
        this.nextQuarterPlan = nextQuarterPlan;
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

    public String getAchievements() {
        return achievements;
    }

    public void setAchievements(String achievements) {
        this.achievements = achievements;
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

    public String getSelfEvaluation() {
        return selfEvaluation;
    }

    public void setSelfEvaluation(String selfEvaluation) {
        this.selfEvaluation = selfEvaluation;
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
        DocSumQuarterCreateDTO that = (DocSumQuarterCreateDTO) o;
        return Objects.equals(id, that.id) &&
                Objects.equals(year, that.year) &&
                Objects.equals(quarter, that.quarter) &&
                Objects.equals(quarterStartDate, that.quarterStartDate) &&
                Objects.equals(quarterEndDate, that.quarterEndDate) &&
                Objects.equals(completedWork, that.completedWork) &&
                Objects.equals(nextQuarterPlan, that.nextQuarterPlan) &&
                Objects.equals(problems, that.problems) &&
                Objects.equals(gains, that.gains) &&
                Objects.equals(achievements, that.achievements) &&
                Objects.equals(workHours, that.workHours) &&
                Objects.equals(completionRate, that.completionRate) &&
                Objects.equals(selfEvaluation, that.selfEvaluation) &&
                Objects.equals(remarks, that.remarks) &&
                Objects.equals(status, that.status);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, year, quarter, quarterStartDate, quarterEndDate, completedWork, nextQuarterPlan, problems, gains, achievements, workHours, completionRate, selfEvaluation, remarks, status);
    }

    @Override
    public String toString() {
        return "DocSumQuarterCreateDTO{" +
                "id='" + id + '\'' +
                ", year=" + year +
                ", quarter=" + quarter +
                ", quarterStartDate=" + quarterStartDate +
                ", quarterEndDate=" + quarterEndDate +
                ", completedWork='" + completedWork + '\'' +
                ", nextQuarterPlan='" + nextQuarterPlan + '\'' +
                ", problems='" + problems + '\'' +
                ", gains='" + gains + '\'' +
                ", achievements='" + achievements + '\'' +
                ", workHours=" + workHours +
                ", completionRate=" + completionRate +
                ", selfEvaluation='" + selfEvaluation + '\'' +
                ", remarks='" + remarks + '\'' +
                ", status=" + status +
                '}';
    }
}
