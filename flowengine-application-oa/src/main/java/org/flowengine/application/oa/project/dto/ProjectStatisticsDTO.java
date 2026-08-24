package org.flowengine.application.oa.project.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 项目统计DTO
 */
public class ProjectStatisticsDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 总项目数 */
    private Long totalCount;

    /** 进行中项目数 */
    private Long ongoingCount;

    /** 已完成项目数 */
    private Long completedCount;

    /** 已暂停项目数 */
    private Long suspendedCount;

    /** 已取消项目数 */
    private Long cancelledCount;

    /** 本月新增项目数 */
    private Long monthNewCount;

    /** 本月完成项目数 */
    private Long monthCompletedCount;

    /** 即将到期项目数 */
    private Long soonExpireCount;

    /** 已超时项目数 */
    private Long overdueCount;

    /** 项目总任务数 */
    private Long totalTaskCount;

    /** 已完成任务数 */
    private Long completedTaskCount;

    /** 进行中任务数 */
    private Long ongoingTaskCount;

    /** 未完成任务数 */
    private Long pendingTaskCount;

    public ProjectStatisticsDTO() {}

    public Long getTotalCount() { return totalCount; }
    public void setTotalCount(Long totalCount) { this.totalCount = totalCount; }

    public Long getOngoingCount() { return ongoingCount; }
    public void setOngoingCount(Long ongoingCount) { this.ongoingCount = ongoingCount; }

    public Long getCompletedCount() { return completedCount; }
    public void setCompletedCount(Long completedCount) { this.completedCount = completedCount; }

    public Long getSuspendedCount() { return suspendedCount; }
    public void setSuspendedCount(Long suspendedCount) { this.suspendedCount = suspendedCount; }

    public Long getCancelledCount() { return cancelledCount; }
    public void setCancelledCount(Long cancelledCount) { this.cancelledCount = cancelledCount; }

    public Long getMonthNewCount() { return monthNewCount; }
    public void setMonthNewCount(Long monthNewCount) { this.monthNewCount = monthNewCount; }

    public Long getMonthCompletedCount() { return monthCompletedCount; }
    public void setMonthCompletedCount(Long monthCompletedCount) { this.monthCompletedCount = monthCompletedCount; }

    public Long getSoonExpireCount() { return soonExpireCount; }
    public void setSoonExpireCount(Long soonExpireCount) { this.soonExpireCount = soonExpireCount; }

    public Long getOverdueCount() { return overdueCount; }
    public void setOverdueCount(Long overdueCount) { this.overdueCount = overdueCount; }

    public Long getTotalTaskCount() { return totalTaskCount; }
    public void setTotalTaskCount(Long totalTaskCount) { this.totalTaskCount = totalTaskCount; }

    public Long getCompletedTaskCount() { return completedTaskCount; }
    public void setCompletedTaskCount(Long completedTaskCount) { this.completedTaskCount = completedTaskCount; }

    public Long getOngoingTaskCount() { return ongoingTaskCount; }
    public void setOngoingTaskCount(Long ongoingTaskCount) { this.ongoingTaskCount = ongoingTaskCount; }

    public Long getPendingTaskCount() { return pendingTaskCount; }
    public void setPendingTaskCount(Long pendingTaskCount) { this.pendingTaskCount = pendingTaskCount; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProjectStatisticsDTO that = (ProjectStatisticsDTO) o;
        return Objects.equals(totalCount, that.totalCount) &&
                Objects.equals(ongoingCount, that.ongoingCount);
    }

    @Override
    public int hashCode() {
        return Objects.hash(totalCount, ongoingCount);
    }

    @Override
    public String toString() {
        return "ProjectStatisticsDTO{" +
                "totalCount=" + totalCount +
                ", ongoingCount=" + ongoingCount +
                ", completedCount=" + completedCount +
                '}';
    }
}
