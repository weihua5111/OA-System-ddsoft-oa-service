package org.flowengine.oaproject.task.application.dto;

import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 创建协同任务请求 DTO
 *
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
        // 故事点：项目任务表单并入任务中心后保留的字段 20261206-chenweihua
        BigDecimal storyPoints,
        String acceptanceCriteria,
        List<String> tags,
        List<Long> participantIds,
        List<Long> ccIds,
        Integer status,
        // 负责人支持手选（原 createTask 硬编码为当前登录人，导致前端选择无效）；
        // 相关目标 / 相关项目为多选关联，落库走 CSV 列 goal_ids / project_ids。
        Long ownerId,
        List<Long> goalIds,
        List<Long> projectIds,
        // P2-01 自定义字段值（key=field_key）；P2-06 所属任务集
        Map<String, Object> customFields,
        Long setId,
        // 任务与模块的关系——任务中心新建任务时指定关联业务，
        // 保存后即可在客户 / 项目 / 合同等对应模块的任务面板中显示。
        String bizType,
        Long bizId,
        String bizName
) {
}