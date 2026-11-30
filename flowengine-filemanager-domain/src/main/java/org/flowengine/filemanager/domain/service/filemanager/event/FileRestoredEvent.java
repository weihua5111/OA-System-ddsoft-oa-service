package org.flowengine.filemanager.domain.service.filemanager.event;

import java.time.LocalDateTime;

/**
 * 文件从回收站还原事件。
 *
 * <p>消费方：审计日志、搜索索引恢复、通知。</p>
 *
 * @param fileId       文件ID
 * @param fileName     文件名
 * @param operatorId   操作用户ID
 * @param occurredAt   发生时间
 */
public record FileRestoredEvent(
        Long fileId,
        String fileName,
        String operatorId,
        LocalDateTime occurredAt
) implements FileDomainEvent {
}
