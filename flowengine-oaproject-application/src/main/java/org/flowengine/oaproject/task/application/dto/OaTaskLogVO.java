package org.flowengine.oaproject.task.application.dto;

import java.time.LocalDateTime;

/**
 * 任务操作日志视图对象（B-P2-03，审计级、不可删）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskLogVO(
        Long id,
        Long taskId,
        String actionType,
        String actionDesc,
        String beforeValue,
        String afterValue,
        Long operatorId,
        String operatorName,
        LocalDateTime createTime,
        Boolean changed
) {
}