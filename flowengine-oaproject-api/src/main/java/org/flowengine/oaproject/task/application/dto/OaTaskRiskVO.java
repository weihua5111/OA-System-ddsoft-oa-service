package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;

/**
 * 任务风险事件视图对象（B-P2-01）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskRiskVO(
        Long id,
        Long taskId,
        String taskTitle,
        Long rootId,
        String riskType,
        String riskTypeName,
        Integer riskLevel,
        String description,
        Integer status,
        String statusName,
        Integer overdueDays,
        LocalDateTime scanTime,
        Long urgeBy,
        String urgeName,
        String urgeComment,
        LocalDateTime urgeTime,
        Long solveBy,
        LocalDateTime solveTime,
        LocalDateTime createTime
) {
}