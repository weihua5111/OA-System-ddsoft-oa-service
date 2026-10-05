package org.flowengine.filemanager.domain.service.filemanager.event;

import java.time.LocalDateTime;

/**
 * 20261005-chenweihua：文件领域事件基类。
 *
 * <p>意图：把「文件发生了什么事」从主流程中解耦出来，供审计日志、搜索索引、通知等
 * 消费方按需订阅。事件本身只承载事实（谁、对哪个文件、做了什么），不携带任何
 * 基础设施依赖，保持领域层纯粹。</p>
 *
 * <p>实现说明：使用 Java 17+ record 作为不可变事件载体，Spring 的
 * {@code ApplicationEventPublisher} 可直接发布任意 POJO，无需继承
 * {@code ApplicationEvent}，因此领域层仍不依赖 Spring。</p>
 *
 * @author chenweihua
 * @since 2026-10-05
 */
public sealed interface FileDomainEvent
        permits FileDeletedEvent, FileRecycledEvent, FileRestoredEvent,
                FileMovedEvent, FileRenamedEvent {

    /** 事件发生时间 */
    LocalDateTime occurredAt();

    /** 事件关联的文件ID */
    Long fileId();

    /** 触发事件的操作用户ID */
    String operatorId();
}
