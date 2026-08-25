package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;

/**
 * 任务拆分段视图对象（B-P2-06）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskSegmentVO(
        Long id,
        Long taskId,
        String name,
        LocalDateTime startTime,
        LocalDateTime endTime,
        Integer progress,
        Integer sortOrder,
        LocalDateTime createTime
) {
}