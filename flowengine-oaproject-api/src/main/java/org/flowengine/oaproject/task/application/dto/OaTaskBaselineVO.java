package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;

/**
 * 基线视图对象（B-P2-05）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskBaselineVO(
        Long id,
        String name,
        Long projectId,
        Integer version,
        Integer isCurrent,
        LocalDateTime createTime
) {
}