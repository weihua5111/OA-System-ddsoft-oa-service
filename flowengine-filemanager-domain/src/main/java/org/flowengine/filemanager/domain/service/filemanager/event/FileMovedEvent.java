package org.flowengine.filemanager.domain.service.filemanager.event;

import java.time.LocalDateTime;

/**
 * 文件被移动事件（变更父目录）。
 *
 * <p>消费方：审计日志、搜索索引（路径变更）、通知、权限继承重算触发。</p>
 *
 * @param fileId           文件ID
 * @param fileName         文件名
 * @param sourceParentId   原父目录ID（根目录为 null）
 * @param targetParentId   目标父目录ID（根目录为 null）
 * @param operatorId       操作用户ID
 * @param occurredAt       发生时间
 */
public record FileMovedEvent(
        Long fileId,
        String fileName,
        Long sourceParentId,
        Long targetParentId,
        String operatorId,
        LocalDateTime occurredAt
) implements FileDomainEvent {
}
