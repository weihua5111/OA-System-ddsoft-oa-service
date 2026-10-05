package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.service.filemanager.event.FileDeletedEvent;
import org.flowengine.filemanager.domain.service.filemanager.event.FileDomainEvent;
import org.flowengine.filemanager.domain.service.filemanager.event.FileMovedEvent;
import org.flowengine.filemanager.domain.service.filemanager.event.FileRecycledEvent;
import org.flowengine.filemanager.domain.service.filemanager.event.FileRenamedEvent;
import org.flowengine.filemanager.domain.service.filemanager.event.FileRestoredEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 20261005-chenweihua：文件领域事件 → 操作审计日志消费者。
 *
 * <p>意图：把「写审计日志」从文件删除/移动/重命名的主流程里解耦出来。主流程只负责发布
 * 事实事件，本监听器负责落审计。采用 {@link TransactionPhase#AFTER_COMMIT}，确保只有主
 * 事务真正提交后才记日志，且记日志失败不会回滚主业务（异常在此消化并告警）。</p>
 *
 * <p>职责单一：只做事件到审计日志的映射，不含任何业务规则。</p>
 *
 * @author chenweihua
 * @since 2026-10-05
 */
@Slf4j
@Component
public class FileEventAuditListener {

    private final FeFileLogService fileLogService;

    public FileEventAuditListener(FeFileLogService fileLogService) {
        this.fileLogService = fileLogService;
    }

    /**
     * 20261005-chenweihua：统一监听所有文件领域事件，按类型映射为审计日志。
     * 说明：彻底删除（FileDeletedEvent）的文件记录已从库中移除，写日志会因找不到文件而跳过，
     * 这属于既有 {@code FeFileLogService.addLog} 的既定语义，不额外处理。
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onFileDomainEvent(FileDomainEvent event) {
        try {
            Integer logType = resolveLogType(event);
            String description = resolveDescription(event);
            fileLogService.addLog(event.fileId(), logType, event.operatorId(),
                    event.operatorId(), null, null, description);
            log.debug("文件事件审计落库: type={}, fileId={}", event.getClass().getSimpleName(), event.fileId());
        } catch (Exception e) {
            // 审计失败不影响主业务，仅告警
            log.warn("文件事件审计落库失败: fileId={}, error={}", event.fileId(), e.getMessage());
        }
    }

    /**
     * 20261005-chenweihua：领域事件 → 审计日志类型映射（对应 FeFileLogService 常量）。
     */
    private Integer resolveLogType(FileDomainEvent event) {
        if (event instanceof FileDeletedEvent) {
            return FeFileLogService.LOG_TYPE_DELETE;
        }
        if (event instanceof FileRecycledEvent) {
            return FeFileLogService.LOG_TYPE_DELETE;
        }
        if (event instanceof FileRestoredEvent) {
            return FeFileLogService.LOG_TYPE_EDIT;
        }
        if (event instanceof FileMovedEvent) {
            return FeFileLogService.LOG_TYPE_MOVE;
        }
        if (event instanceof FileRenamedEvent) {
            return FeFileLogService.LOG_TYPE_EDIT;
        }
        return FeFileLogService.LOG_TYPE_ACCESS;
    }

    /**
     * 20261005-chenweihua：领域事件 → 审计描述文本。
     */
    private String resolveDescription(FileDomainEvent event) {
        if (event instanceof FileRenamedEvent renamed) {
            return "重命名为 " + renamed.newName();
        }
        if (event instanceof FileMovedEvent) {
            return "移动到其他目录";
        }
        return null;
    }
}
