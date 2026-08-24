package org.flowengine.oaproject.task.application.dto;

import java.io.Serializable;
import java.util.List;

/**
 * 任务树形VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record TaskTreeVO(
    Long id,
    String title,
    Integer status,
    Integer priority,
    String emergenry,
    Long executorId,
    String executorName,
    String executorPhoto,
    String deadline,
    Integer progress,
    boolean hasChildren,
    int childCount,
    List<TaskTreeVO> children
) implements Serializable {
}
