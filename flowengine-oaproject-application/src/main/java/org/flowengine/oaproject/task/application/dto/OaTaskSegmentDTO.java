package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 任务拆分段入参（B-P2-06）
 *
 * @param taskId    任务ID
 * @param name      分段名称
 * @param startTime 分段开始
 * @param endTime   分段结束
 * @param progress  分段进度 0-100
 * @param sortOrder 排序号
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskSegmentDTO(
        @NotNull(message = "任务ID不能为空") Long taskId,
        String name,
        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime,
        Integer progress,
        Integer sortOrder
) {
}