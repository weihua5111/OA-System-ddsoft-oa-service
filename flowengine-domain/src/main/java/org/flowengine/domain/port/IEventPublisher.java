package org.flowengine.domain.port;

import org.flowengine.domain.event.DomainEvent;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * 领域事件发布器端口接口（输出端口 - 驱动/次端口）
 *
 * 六边形架构设计：
 * - 位于领域层（flowengine-domain），不依赖任何外部框架
 * - 定义领域事件发布的标准化接口
 * - 由基础设施层实现，支持 Spring Event 或 MQ
 *
 * 设计原则：
 * - 事件是不可变的，代表已完成的事实
 * - 事件发布采用异步模式，避免阻塞主流程
 * - 支持多个事件批量发布
 * - 事件发布失败应有降级处理
 *
 * 使用示例：
 * ```java
 * @Service
 * public class DomainEventPublisherImpl implements IEventPublisher {
 *     private final ApplicationEventPublisher springPublisher;
 *     private final RocketMQTemplate mqTemplate;
 *
 *     @Override
 *     public void publish(DomainEvent event) {
 *         // 同步发布到 Spring Event
 *         springPublisher.publishEvent(event);
 *         // 异步发布到 MQ
 *         mqTemplate.asyncSend("topic", event);
 *     }
 * }
 * ```
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
public interface IEventPublisher {

    /**
     * 发布单个领域事件
     *
     * @param event 领域事件
     */
    void publish(DomainEvent event);

    /**
     * 异步发布单个领域事件
     *
     * @param event 领域事件
     * @return 异步结果
     */
    default CompletableFuture<Void> publishAsync(DomainEvent event) {
        return CompletableFuture.runAsync(() -> publish(event));
    }

    /**
     * 批量发布领域事件
     *
     * @param events 领域事件列表
     */
    default void publish(List<DomainEvent> events) {
        events.forEach(this::publish);
    }

    /**
     * 异步批量发布领域事件
     *
     * @param events 领域事件列表
     * @return 异步结果
     */
    default CompletableFuture<Void> publishAsync(List<DomainEvent> events) {
        return CompletableFuture.runAsync(() -> publish(events));
    }

    /**
     * 发布带事务的领域事件
     * 确保事件在事务提交后才发布
     *
     * @param event 领域事件
     */
    void publishAfterCommit(DomainEvent event);
}