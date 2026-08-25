package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;

/**
 * 基线快照条目（B-P2-05，用于序列化到 snapshot JSON 及两版对比）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskBaselineItemVO(
        Long taskId,
        String taskNo,
        String title,
        LocalDateTime planStart,
        LocalDateTime planEnd,
        Integer progress,
        Integer status
) {
}