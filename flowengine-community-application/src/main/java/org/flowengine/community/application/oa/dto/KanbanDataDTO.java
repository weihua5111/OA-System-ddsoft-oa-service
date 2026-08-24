package org.flowengine.community.application.oa.dto;

import java.util.List;

/**
 * 看板数据DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record KanbanDataDTO(
    String projectId,
    String projectName,
    List<KanbanColumnDTO> columns,
    int totalTasks,
    int completedTasks
) {
}
