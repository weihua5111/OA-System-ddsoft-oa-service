package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * 任务工时填报入参（B-P1-04）
 *
 * @param taskId   任务ID
 * @param workDate 工时日期
 * @param hours    填报工时(小时)
 * @param content  工作内容说明
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskWorklogCreateDTO(
        @NotNull Long taskId,
        @NotNull LocalDate workDate,
        @Min(0) @Max(24) Integer hours,
        @NotBlank String content
) {
}