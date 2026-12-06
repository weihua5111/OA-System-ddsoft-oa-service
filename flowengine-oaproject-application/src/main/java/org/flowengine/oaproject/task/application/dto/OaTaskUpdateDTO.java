package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 更新协同任务请求 DTO
 *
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
        // 故事点：项目任务表单并入任务中心后保留的字段 20261206-chenweihua
        BigDecimal storyPoints,
        String acceptanceCriteria,
        List<String> tags,
        List<Long> participantIds,
        List<Long> ccIds,
        // 任务详情新增可输入项（实际开始 / 实际结束 / 实际工时）
        // 与负责人手选、相关目标 / 相关项目多选关联；update_time 仍由服务端自动维护，不在此开放。
        Long ownerId,
        LocalDateTime actualStart,
        LocalDateTime actualEnd,
        Integer actualHours,
        List<Long> goalIds,
        List<Long> projectIds,
        // P2-01 自定义字段值（key=field_key）；P2-06 所属任务集
        java.util.Map<String, Object> customFields,
        Long setId,
        // 模块关联可在编辑时补录 / 改绑，改完立即影响模块任务面板
        String bizType,
        Long bizId,
        String bizName
) {
}