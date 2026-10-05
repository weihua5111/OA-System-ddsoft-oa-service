package org.flowengine.filemanager.domain.service.filemanager.event;

import java.time.LocalDateTime;

/**
 * 20261005-chenweihua：文件被彻底删除事件（从回收站永久删除）。
 *
 * <p>消费方：审计日志、搜索索引清理、物理文件生命周期治理、通知。</p>
 *
 * @param fileId     文件ID
 * @param fileName   文件名
 * @param filePath   物理路径（用于索引清理/血缘追溯）
 * @param fileHref   访问路径
 * @param operatorId 操作用户ID
 * @param occurredAt 发生时间
 * @author chenweihua
 * @since 2026-10-05
 */
public record FileDeletedEvent(
        Long fileId,
        String fileName,
        String filePath,
        String fileHref,
        String operatorId,
        LocalDateTime occurredAt
) implements FileDomainEvent {
}
