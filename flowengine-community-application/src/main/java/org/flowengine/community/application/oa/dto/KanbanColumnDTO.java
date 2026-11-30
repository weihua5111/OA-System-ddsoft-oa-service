package org.flowengine.community.application.oa.dto;

import java.util.List;

/**
 * 看板列DTO
 *
 */
public record KanbanColumnDTO(
    String id,
    String name,
    int taskCount,
    List<KanbanTaskDTO> tasks
) {
}
