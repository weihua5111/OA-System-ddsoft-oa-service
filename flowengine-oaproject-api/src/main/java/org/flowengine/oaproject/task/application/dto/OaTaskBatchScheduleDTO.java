package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * 批量排程入参（B-P2-06 甘特批量平移工期）
 *
 * @param taskIds   待平移任务ID列表
 * @param shiftDays 平移天数（正=顺延，负=提前）
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskBatchScheduleDTO(
        @NotEmpty(message = "待排程任务不能为空") List<Long> taskIds,
        @NotNull(message = "平移天数不能为空") Integer shiftDays
) {
}