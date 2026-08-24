package org.flowengine.domain.event;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260409-ChenWeihua-新增：事件存储接口
 *
 * 定义事件持久化的标准操作，支持事件溯源。
 *
 * 设计原则：
 * - append: 追加新事件到事件流
 * - getEvents: 获取指定聚合根的所有事件
 * - getEvents(Long, LocalDateTime): 获取指定聚合根在特定时间点之后的事件
 *
 * 实现类：
 * - JpaEventStore: JPA 实现
 * - MyBatisEventStore: MyBatis-Plus 实现
 *
 * @author ChenWeihua
 */
public interface EventStore {

    /**
     * 20260409-ChenWeihua-追加事件到事件存储
     *
     * @param event 领域事件
     */
    void append(DomainEvent event);

    /**
     * 20260409-ChenWeihua-批量追加事件
     *
     * @param events 领域事件列表
     */
    default void append(List<DomainEvent> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        for (DomainEvent event : events) {
            append(event);
        }
    }

    /**
     * 20260409-ChenWeihua-获取指定聚合根的所有事件
     *
     * @param aggregateId 聚合根ID
     * @return 事件列表（按时间顺序）
     */
    List<DomainEvent> getEvents(Long aggregateId);

    /**
     * 20260409-ChenWeihua-获取指定聚合根在特定时间点之后的事件
     *
     * @param aggregateId 聚合根ID
     * @param since 起始时间
     * @return 事件列表（按时间顺序）
     */
    List<DomainEvent> getEvents(Long aggregateId, LocalDateTime since);

    /**
     * 20260409-ChenWeihua-获取指定聚合根在特定时间范围内的事件
     *
     * @param aggregateId 聚合根ID
     * @param from 起始时间
     * @param to 结束时间
     * @return 事件列表（按时间顺序）
     */
    default List<DomainEvent> getEvents(Long aggregateId, LocalDateTime from, LocalDateTime to) {
        return List.of();
    }

    /**
     * 20260409-ChenWeihua-获取指定聚合根在特定版本之后的事件
     *
     * @param aggregateId 聚合根ID
     * @param fromVersion 起始版本（不包含）
     * @return 事件列表（按时间顺序）
     */
    default List<DomainEvent> getEventsSinceVersion(Long aggregateId, Long fromVersion) {
        return List.of();
    }

    /**
     * 20260409-ChenWeihua-获取指定聚合根的当前版本号
     *
     * @param aggregateId 聚合根ID
     * @return 当前版本号，如果不存在返回0
     */
    default Long getCurrentVersion(Long aggregateId) {
        List<DomainEvent> events = getEvents(aggregateId);
        if (events == null || events.isEmpty()) {
            return 0L;
        }
        return events.get(events.size() - 1).getVersion();
    }

    /**
     * 20260409-ChenWeihua-检查是否存在指定聚合根的事件
     *
     * @param aggregateId 聚合根ID
     * @return true=存在
     */
    default boolean hasEvents(Long aggregateId) {
        return !getEvents(aggregateId).isEmpty();
    }

    /**
     * 20260409-ChenWeihua-删除指定聚合根的所有事件（谨慎使用）
     *
     * 通常用于测试或数据修复场景
     *
     * @param aggregateId 聚合根ID
     */
    default void deleteEvents(Long aggregateId) {
        throw new UnsupportedOperationException("删除事件操作未实现");
    }
}
