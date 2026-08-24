package org.flowengine.oaproject.task.application.dto;

/**
 * 协同任务统计 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskStatisticsVO(
        long total,
        long finished,
        long unfinished,
        long inProgress,
        long overdue,
        long cancelled
) {

    /** 兼容旧构造：进展/完成/未完成 */
    public OaTaskStatisticsVO(long total, long finished, long unfinished) {
        this(total, finished, unfinished, 0L, 0L, 0L);
    }
}