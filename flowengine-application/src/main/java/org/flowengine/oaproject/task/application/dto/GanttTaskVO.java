package org.flowengine.oaproject.task.application.dto;

import java.io.Serializable;

/**
 * 甘特图任务VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record GanttTaskVO(
    Long id,
    String title,
    Long parentId,
    String startDate,
    String endDate,
    Integer progress,
    String assignee,
    String executorName,
    Integer status
) implements Serializable {
}
