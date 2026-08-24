package org.flowengine.application.oa.docsum.dto;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 季度工作纪实VO
 *
 * @author 陈伟华
 */
public class DocSumQuarterVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 用户ID */
    private Long userId;

    /** 用户名 */
    private String userName;

    /** 部门ID */
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /** 年份 */
    private Integer year;

    /** 季度 */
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

    /** 状态(0-草稿 1-已提交) */
    private Integer status;

    /** 状态名称 */
    private String statusName;

    /** 提交时间 */
    private LocalDateTime submitTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    public DocSumQuarterVO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public Long getDeptId() {
        return deptId;
    }

    public void setDeptId(Long deptId) {
        this.deptId = deptId;
    }

    public String getDeptName() {
        return deptName;
    }

    public void setDeptName(String deptName) {
        this.deptName = deptName;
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

    public String getStatusName() {
        return statusName;
    }

    public void setStatusName(String statusName) {
        this.statusName = statusName;
    }

    public LocalDateTime getSubmitTime() {
        return submitTime;
    }

    public void setSubmitTime(LocalDateTime submitTime) {
        this.submitTime = submitTime;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DocSumQuarterVO that = (DocSumQuarterVO) o;
        return Objects.equals(id, that.id) &&
                Objects.equals(userId, that.userId) &&
                Objects.equals(userName, that.userName) &&
                Objects.equals(deptId, that.deptId) &&
                Objects.equals(deptName, that.deptName) &&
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
                Objects.equals(status, that.status) &&
                Objects.equals(statusName, that.statusName) &&
                Objects.equals(submitTime, that.submitTime) &&
                Objects.equals(createTime, that.createTime) &&
                Objects.equals(updateTime, that.updateTime);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, userId, userName, deptId, deptName, year, quarter, quarterStartDate, quarterEndDate, completedWork, nextQuarterPlan, problems, gains, achievements, workHours, completionRate, selfEvaluation, remarks, status, statusName, submitTime, createTime, updateTime);
    }

    @Override
    public String toString() {
        return "DocSumQuarterVO{" +
                "id='" + id + '\'' +
                ", userId=" + userId +
                ", userName='" + userName + '\'' +
                ", deptId=" + deptId +
                ", deptName='" + deptName + '\'' +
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
                ", statusName='" + statusName + '\'' +
                ", submitTime=" + submitTime +
                ", createTime=" + createTime +
                ", updateTime=" + updateTime +
                '}';
    }
}
