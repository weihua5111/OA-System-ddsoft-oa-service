package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 甘特图任务节点 DTO（供 /oa/task/view/gantt 直渲）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record GanttTaskVO(
        Long id,
        String name,
        LocalDate start,
        LocalDate end,
        int progress,
        Integer status,
        String statusName,
        Integer priority,
        String ownerName,
        String customClass,
        List<Dependency> dependencies
) {

    /** 依赖项 */
    public record Dependency(Long id, String taskId, String type) {
    }
}