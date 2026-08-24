package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * 周期任务入参（B-P2-06）
 *
 * @param taskId      任务ID
 * @param freq        周期维度 daily/weekly/monthly
 * @param intervalNum 间隔周期数
 * @param dayOfWeek   周几 1-7 逗号分隔
 * @param dayOfMonth  每月几号
 * @param startDate   生效开始日期
 * @param endDate     生效结束日期
 * @param enabled     是否启用 1启用/0停用
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskRecurrenceDTO(
        @NotNull(message = "任务ID不能为空") Long taskId,
        @NotNull(message = "周期维度不能为空") String freq,
        Integer intervalNum,
        String dayOfWeek,
        Integer dayOfMonth,
        @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
        @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate,
        Integer enabled
) {
}