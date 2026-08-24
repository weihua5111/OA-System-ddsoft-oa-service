package org.flowengine.workflow.application.workflow.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

/**
 * 流程版本发布事件。
 *
 * <p>20260724-新增（ADR-0010 流程定义版本化快照）：当 ProcessVersionApplicationService.publish()
 * 把全量快照写入 {@code fe_wf_process_definition} 表成功（主事务 commit）后发布该事件。
 *
 * <p>用途：
 * <ul>
 *   <li>审计：记录"何时发布了哪个流程的哪个 version"；</li>
 *   <li>缓存刷新：清除该流程在前端的缓存（如果存在）；</li>
 *   <li>后续扩展：消息通知、外部系统同步等。</li>
 * </ul>
 *
 * <p>为什么用事件而不是直接同步调用：和 {@link InstanceStartedEvent} 同理——
 * 解耦"发布版本"和"对其他系统的副作用"，保证版本快照写入失败/慢不影响业务流。
 *
 * @author 陈伟华
 * @since 2026-07-24
 */
@Getter
public class ProcessVersionPublishedEvent extends ApplicationEvent {

    private static final long serialVersionUID = 1L;

    /** 流程模型 key（如 model_029d138dcf3e43a7） */
    private final String modelKey;

    /** 新发布的 version 号（从 1 开始自增） */
    private final Integer version;

    /** 新版本的 fe_wf_process_definition.id（业务主键） */
    private final Long versionDbId;

    /** 新版本的 SHA-256 哈希（用于审计追溯） */
    private final String snapshotHash;

    /** 操作人 ID */
    private final String operatorId;

    public ProcessVersionPublishedEvent(Object source,
                                        String modelKey,
                                        Integer version,
                                        Long versionDbId,
                                        String snapshotHash,
                                        String operatorId) {
        super(source);
        this.modelKey = modelKey;
        this.version = version;
        this.versionDbId = versionDbId;
        this.snapshotHash = snapshotHash;
        this.operatorId = operatorId;
    }
}
