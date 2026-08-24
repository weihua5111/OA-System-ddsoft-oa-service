package org.flowengine.community.facade.dto;

import java.util.Map;

/**
 * 项目统计DTO
 *
 * @author 陈伟华
 */
public record ProjectStatisticsDTO(
    long totalCount,
    long planningCount,
    long inProgressCount,
    long completedCount,
    long suspendedCount,
    double avgProgress,
    Map<String, Long> typeDistribution,
    Map<String, Long> weeklyCreated
) {
}
