package org.flowengine.application.oa.task.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 任务统计DTO
 */
public class TaskCountDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 总数 */
    private Long countAll;

    /** 未分配 */
    private Long countUnAssign;

    /** 未开始 */
    private Long countUnstarted;

    /** 进行中 */
    private Long countOngoing;

    /** 超时 */
    private Long countTimeOut;

    /** 暂停 */
    private Long countPause;

    /** 已完成 */
    private Long countFinished;

    /** 抄送给我 */
    private Long countCopyTo;

    /** 由我创建 */
    private Long countCreateBy;

    /** 由我负责 */
    private Long countCopyBy;

    /** @我 */
    private Long countAtMe;

    public TaskCountDTO() {}

    public Long getCountAll() { return countAll; }
    public void setCountAll(Long countAll) { this.countAll = countAll; }

    public Long getCountUnAssign() { return countUnAssign; }
    public void setCountUnAssign(Long countUnAssign) { this.countUnAssign = countUnAssign; }

    public Long getCountUnstarted() { return countUnstarted; }
    public void setCountUnstarted(Long countUnstarted) { this.countUnstarted = countUnstarted; }

    public Long getCountOngoing() { return countOngoing; }
    public void setCountOngoing(Long countOngoing) { this.countOngoing = countOngoing; }

    public Long getCountTimeOut() { return countTimeOut; }
    public void setCountTimeOut(Long countTimeOut) { this.countTimeOut = countTimeOut; }

    public Long getCountPause() { return countPause; }
    public void setCountPause(Long countPause) { this.countPause = countPause; }

    public Long getCountFinished() { return countFinished; }
    public void setCountFinished(Long countFinished) { this.countFinished = countFinished; }

    public Long getCountCopyTo() { return countCopyTo; }
    public void setCountCopyTo(Long countCopyTo) { this.countCopyTo = countCopyTo; }

    public Long getCountCreateBy() { return countCreateBy; }
    public void setCountCreateBy(Long countCreateBy) { this.countCreateBy = countCreateBy; }

    public Long getCountCopyBy() { return countCopyBy; }
    public void setCountCopyBy(Long countCopyBy) { this.countCopyBy = countCopyBy; }

    public Long getCountAtMe() { return countAtMe; }
    public void setCountAtMe(Long countAtMe) { this.countAtMe = countAtMe; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskCountDTO that = (TaskCountDTO) o;
        return Objects.equals(countAll, that.countAll) && Objects.equals(countOngoing, that.countOngoing);
    }

    @Override
    public int hashCode() {
        return Objects.hash(countAll, countOngoing);
    }

    @Override
    public String toString() {
        return "TaskCountDTO{" +
                "countAll=" + countAll +
                ", countOngoing=" + countOngoing +
                ", countFinished=" + countFinished +
                '}';
    }
}
