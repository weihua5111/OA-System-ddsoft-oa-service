package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 更新协同任务请求 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskUpdateDTO(
        @NotNull(message = "任务ID不能为空") Long id,
        String title,
        String description,
        String type,
        String category,
        Integer priority,
        Long parentId,
        Long projectId,
        Long moduleId,
        LocalDateTime planStart,
        LocalDateTime planEnd,
        LocalDateTime dueDate,
        Integer progress,
        Integer estHours,
        Integer weight,
        Integer riskLevel,
        String acceptanceCriteria,
        List<String> tags,
        List<Long> participantIds,
        List<Long> ccIds
) {
}