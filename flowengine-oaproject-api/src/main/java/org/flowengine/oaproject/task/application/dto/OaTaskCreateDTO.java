package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 创建协同任务请求 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskCreateDTO(
        @NotBlank(message = "任务标题不能为空") String title,
        String description,
        String type,
        String category,
        Integer priority,
        Long parentId,
        Long projectId,
        Long moduleId,
        Long deptId,
        LocalDateTime planStart,
        LocalDateTime planEnd,
        LocalDateTime dueDate,
        Integer estHours,
        Integer weight,
        String acceptanceCriteria,
        List<String> tags,
        List<Long> participantIds,
        List<Long> ccIds,
        Integer status
) {
}