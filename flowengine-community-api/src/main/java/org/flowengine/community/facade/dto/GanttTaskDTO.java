package org.flowengine.community.facade.dto;

import java.util.List;

/**
 * 甘特图任务DTO
 *
 * @author 陈伟华
 */
public record GanttTaskDTO(
    String id,
    String title,
    String parentId,
    String startDate,
    String endDate,
    Integer progress,
    List<GanttTaskDTO> children
) {
}
