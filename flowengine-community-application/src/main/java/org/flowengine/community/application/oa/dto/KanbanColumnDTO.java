package org.flowengine.community.application.oa.dto;

import java.util.List;

/**
 * 看板列DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record KanbanColumnDTO(
    String id,
    String name,
    int taskCount,
    List<KanbanTaskDTO> tasks
) {
}
