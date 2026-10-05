package org.flowengine.filemanager.domain.service.filemanager.event;

import java.time.LocalDateTime;

/**
 * 20261005-chenweihua：文件被重命名事件。
 *
 * <p>消费方：审计日志、搜索索引（标题变更）、通知。</p>
 *
 * @param fileId       文件ID
 * @param oldName      原文件名
 * @param newName      新文件名
 * @param operatorId   操作用户ID
 * @param occurredAt   发生时间
 * @author chenweihua
 * @since 2026-10-05
 */
public record FileRenamedEvent(
        Long fileId,
        String oldName,
        String newName,
        String operatorId,
        LocalDateTime occurredAt
) implements FileDomainEvent {
}
