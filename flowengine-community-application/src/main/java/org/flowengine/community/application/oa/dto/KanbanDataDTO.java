package org.flowengine.community.application.oa.dto;

import java.util.List;

/**
 * 看板数据DTO
 *
 */
public record KanbanDataDTO(
    String projectId,
    String projectName,
    List<KanbanColumnDTO> columns,
    int totalTasks,
    int completedTasks
) {
}
