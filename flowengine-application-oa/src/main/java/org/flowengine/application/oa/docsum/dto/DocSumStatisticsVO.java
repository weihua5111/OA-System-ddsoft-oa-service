package org.flowengine.application.oa.docsum.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 工作纪实统计VO
 *
 * @author 陈伟华
 */
public class DocSumStatisticsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 统计用户ID */
    private Long userId;

    /** 统计用户名 */
    private String userName;

    /** 开始日期 */
    private String startDate;

    /** 结束日期 */
    private String endDate;

    /** 日工作纪实数量 */
    private Long dayCount;

    /** 周工作纪实数量 */
    private Long weekCount;

    /** 月工作纪实数量 */
    private Long monthCount;

    /** 季度工作纪实数量 */
    private Long quarterCount;

    /** 已提交数量 */
    private Long submittedCount;

    /** 草稿数量 */
    private Long draftCount;

    /** 总工作量(小时) */
    private Double totalWorkHours;

    /** 完成率(%) */
    private Integer completionRate;

    /** 平均每天工作时长(小时) */
    private Double avgDailyHours;

    public DocSumStatisticsVO() {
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

    public Long getDayCount() {
        return dayCount;
    }

    public void setDayCount(Long dayCount) {
        this.dayCount = dayCount;
    }

    public Long getWeekCount() {
        return weekCount;
    }

    public void setWeekCount(Long weekCount) {
        this.weekCount = weekCount;
    }

    public Long getMonthCount() {
        return monthCount;
    }

    public void setMonthCount(Long monthCount) {
        this.monthCount = monthCount;
    }

    public Long getQuarterCount() {
        return quarterCount;
    }

    public void setQuarterCount(Long quarterCount) {
        this.quarterCount = quarterCount;
    }

    public Long getSubmittedCount() {
        return submittedCount;
    }

    public void setSubmittedCount(Long submittedCount) {
        this.submittedCount = submittedCount;
    }

    public Long getDraftCount() {
        return draftCount;
    }

    public void setDraftCount(Long draftCount) {
        this.draftCount = draftCount;
    }

    public Double getTotalWorkHours() {
        return totalWorkHours;
    }

    public void setTotalWorkHours(Double totalWorkHours) {
        this.totalWorkHours = totalWorkHours;
    }

    public Integer getCompletionRate() {
        return completionRate;
    }

    public void setCompletionRate(Integer completionRate) {
        this.completionRate = completionRate;
    }

    public Double getAvgDailyHours() {
        return avgDailyHours;
    }

    public void setAvgDailyHours(Double avgDailyHours) {
        this.avgDailyHours = avgDailyHours;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DocSumStatisticsVO that = (DocSumStatisticsVO) o;
        return Objects.equals(userId, that.userId) &&
                Objects.equals(userName, that.userName) &&
                Objects.equals(startDate, that.startDate) &&
                Objects.equals(endDate, that.endDate) &&
                Objects.equals(dayCount, that.dayCount) &&
                Objects.equals(weekCount, that.weekCount) &&
                Objects.equals(monthCount, that.monthCount) &&
                Objects.equals(quarterCount, that.quarterCount) &&
                Objects.equals(submittedCount, that.submittedCount) &&
                Objects.equals(draftCount, that.draftCount) &&
                Objects.equals(totalWorkHours, that.totalWorkHours) &&
                Objects.equals(completionRate, that.completionRate) &&
                Objects.equals(avgDailyHours, that.avgDailyHours);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, userName, startDate, endDate, dayCount, weekCount, monthCount, quarterCount, submittedCount, draftCount, totalWorkHours, completionRate, avgDailyHours);
    }

    @Override
    public String toString() {
        return "DocSumStatisticsVO{" +
                "userId=" + userId +
                ", userName='" + userName + '\'' +
                ", startDate='" + startDate + '\'' +
                ", endDate='" + endDate + '\'' +
                ", dayCount=" + dayCount +
                ", weekCount=" + weekCount +
                ", monthCount=" + monthCount +
                ", quarterCount=" + quarterCount +
                ", submittedCount=" + submittedCount +
                ", draftCount=" + draftCount +
                ", totalWorkHours=" + totalWorkHours +
                ", completionRate=" + completionRate +
                ", avgDailyHours=" + avgDailyHours +
                '}';
    }
}
