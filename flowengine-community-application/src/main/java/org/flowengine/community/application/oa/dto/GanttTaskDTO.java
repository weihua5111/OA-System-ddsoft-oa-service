package org.flowengine.community.application.oa.dto;

import java.util.List;

/**
 * 甘特图任务DTO
 *
 * @author 陈伟华
 * @since JDK 25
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
