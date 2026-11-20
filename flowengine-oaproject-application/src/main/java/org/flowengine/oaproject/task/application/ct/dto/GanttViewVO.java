package org.flowengine.oaproject.task.application.ct.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 20261116-chenweihua：甘特视图契约（ct 重构 T0-06）
 * CPM 字段真实下发（根治旧 GanttTaskVO 缺 totalFloat/freeFloat/critical 的假能力）。
 * id 等数字经宿主 write-numbers-as-strings 以字符串下发，前端按字符串处理。
 */
public record GanttViewVO(List<GanttTaskVO> tasks, List<DependencyVO> dependencies) {

    public record GanttTaskVO(
            Long id,
            String taskNo,
            String title,
            String statusCode,
            Integer priority,
            Long ownerId,
            String ownerName,
            Long parentId,
            LocalDateTime planStart,
            LocalDateTime planEnd,
            LocalDateTime actualStart,
            LocalDateTime actualEnd,
            LocalDateTime dueDate,
            Integer progress,
            BigDecimal estHours,
            BigDecimal actualHours,
            boolean blocked,
            String blockReason,
            int durationDays,
            int totalFloat,
            int freeFloat,
            boolean critical) {
    }

    public record DependencyVO(Long taskId, Long targetTaskId, String depType, Integer lagDays) {
    }
}