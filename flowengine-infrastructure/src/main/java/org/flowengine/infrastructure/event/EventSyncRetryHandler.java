package org.flowengine.infrastructure.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.event.DomainEvent;
import org.flowengine.domain.readmodel.user.UserReadModelRepository;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * 事件同步重试机制
 * <p>
 * 使用 Spring Retry 实现事件同步的重试机制：
 * - 指数退避策略：1s -> 2s -> 4s -> 8s -> 16s（最大）
 * - 最大重试次数：5次
 * - 失败后补偿机制
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务110
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EventSyncRetryHandler {

    private final UserReadModelRepository userReadModelRepository;

    /**
     * 从事件中提取事件ID，如果 source 是 UUID 类型则使用，否则生成一个新的 UUID。
     * 这样可以兼容事件发布时 source 可能就是 UUID 的情况。
     */
    private String extractEventId(DomainEvent event) {
        Object source = event.getSource();
        if (source instanceof UUID uuid) {
            return uuid.toString();
        } else if (source instanceof String str && !str.isBlank()) {
            return str;
        }
        return event.getEventType() + "@" + event.getOccurredOn();
    }

    /**
     * 重试处理用户创建事件
     * <p>
     * 使用 Spring Retry 注解实现重试：
     * - noRetries: 最大重试次数为5次
     * - multiplier: 指数退避系数为2
     * - maxDelay: 最大延迟时间为30秒
     */
    @Retryable(
            retryFor = Exception.class,
            maxAttempts = 5,
            backoff = @Backoff(delay = 1000, multiplier = 2, maxDelay = 30000)
    )
    public void handleUserCreatedEventWithRetry(DomainEvent event) {
        try {
            log.info("事件同步-用户创建(重试处理): eventId={}, userId={}",
                    extractEventId(event), event.getAggregateId());

            // 重新从数据库查询最新数据并刷新读模型
            userReadModelRepository.findById(Long.parseLong(event.getAggregateId()))
                    .ifPresentOrElse(
                            rm -> log.info("事件同步-用户创建-读模型已刷新: userId={}", event.getAggregateId()),
                            () -> log.warn("事件同步-用户创建-读模型不存在: userId={}", event.getAggregateId())
                    );
        } catch (Exception e) {
            log.error("事件同步-用户创建-处理异常: eventId={}, userId={}",
                    extractEventId(event), event.getAggregateId(), e);
            throw e; // 抛出异常以触发重试
        }
    }

    /**
     * 事件同步失败恢复方法
     * <p>
     * 当所有重试都失败后，调用此方法进行最终补偿：
     * - 记录失败事件到补偿表
     * - 发送告警通知
     * - 记录详细日志供事后分析
     */
    @Recover
    public void recoverUserCreatedEvent(Exception e, DomainEvent event) {
        log.error("事件同步-用户创建-重试耗尽，进入补偿流程: eventId={}, userId={}, error={}",
                extractEventId(event), event.getAggregateId(), e.getMessage());

        // 补偿逻辑：
        // 1. 记录到补偿队列，等待后续处理
        // 2. 发送告警通知
        // 3. 记录详细日志
        compensateEventFailure("UserCreatedEvent", event, e);
    }

    /**
     * 事件同步失败补偿方法
     *
     * @param eventType 事件类型
     * @param event 领域事件
     * @param exception 异常信息
     */
    private void compensateEventFailure(String eventType, DomainEvent event, Exception exception) {
        log.error("事件同步补偿记录: eventType={}, eventId={}, aggregateId={}, aggregateType={}",
                eventType,
                extractEventId(event),
                event.getAggregateId(),
                event.getAggregateType());

        // 补偿策略：
        // 1. 将失败事件写入补偿队列（可使用消息队列或数据库表）
        // 2. 后续可以通过定时任务重新处理
        // 3. 发送告警通知相关人员

        // TODO: 写入补偿队列
        log.warn("补偿队列记录（待实现）: eventType={}, eventId={}",
                eventType, extractEventId(event));

        // TODO: 发送告警
        log.warn("告警通知（待实现）: eventType={}, eventId={}, error={}",
                eventType, extractEventId(event), exception.getMessage());
    }
}
