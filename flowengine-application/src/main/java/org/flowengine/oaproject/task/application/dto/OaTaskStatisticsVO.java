package org.flowengine.oaproject.task.application.dto;

import java.io.Serializable;
import java.util.Map;

/**
 * OA任务统计VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskStatisticsVO(
    Long total,
    Long unassigned,
    Long unstarted,
    Long ongoing,
    Long overdue,
    Long completed,
    Long paused,
    Long draft,
    Long archived,
    double overdueRate,
    double completionRate,
    Map<Integer, Long> statusDistribution,
    Map<Integer, Long> priorityDistribution,
    Map<Integer, Long> executorDistribution
) implements Serializable {
}
