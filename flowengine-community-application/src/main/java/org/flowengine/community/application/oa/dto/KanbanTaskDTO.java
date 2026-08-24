package org.flowengine.community.application.oa.dto;

import java.util.List;

/**
 * 看板任务DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record KanbanTaskDTO(
    String id,
    String title,
    String status,
    String priority,
    String assigneeId,
    String assigneeName,
    String dueDate,
    Integer progress
) {
}
