package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 周期任务视图对象（B-P2-06）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskRecurrenceVO(
        Long id,
        Long taskId,
        String freq,
        Integer intervalNum,
        String dayOfWeek,
        Integer dayOfMonth,
        LocalDate startDate,
        LocalDate endDate,
        Integer enabled,
        LocalDateTime createTime
) {
}