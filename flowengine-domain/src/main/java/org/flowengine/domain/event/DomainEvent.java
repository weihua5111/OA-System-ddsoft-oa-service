package org.flowengine.domain.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

/**
 * 领域事件基类（纯 POJO 版）
 *
 * 本类不继承 Spring 的 ApplicationEvent，以保持领域层的纯净性。
 * 事件发布由应用层通过 DomainEventPublisher 统一处理。
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public abstract class DomainEvent implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    /** 事件ID（UUID） */
    private final String eventId;

    /** 聚合根类型 */
    private final String aggregateType;

    /** 聚合根ID */
    private final String aggregateId;

    /** 事件版本 */
    private final Long version;

    /** 事件时间戳 */
    private final Instant occurredOn;

    /** 事件类型 */
    private final String eventType;

    /** 事件源对象（用于追踪） */
    private final Object source;

    /**
     * @param source      事件源对象（仅用于日志追踪，不参与相等性判断，传入 null 即可）
     * @param aggregateType 聚合根类型
     * @param aggregateId   聚合根ID
     * @param version       事件版本
     * @param eventType     事件类型
     */
    protected DomainEvent(Object source, String aggregateType, String aggregateId, Long version, String eventType) {
        this.eventId = UUID.randomUUID().toString();
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.version = version;
        this.occurredOn = Instant.now();
        this.eventType = eventType;
        this.source = source;
    }

    /** 获取事件ID */
    public String getEventId() { return eventId; }

    /** 获取事件源对象 */
    public Object getSource() { return source; }

    /** 获取聚合根类型 */
    public String getAggregateType() { return aggregateType; }

    /** 获取聚合根ID */
    public String getAggregateId() { return aggregateId; }

    /** 获取事件版本 */
    public Long getVersion() { return version; }

    /** 获取事件时间戳 */
    public Instant getOccurredOn() { return occurredOn; }

    /** 获取事件类型 */
    public String getEventType() { return eventType; }

    /** 序列化为JSON字符串（用于持久化） */
    public String toJson() {
        try {
            return MAPPER.writeValueAsString(this);
        } catch (Exception e) {
            throw new RuntimeException("事件序列化失败: " + getEventType(), e);
        }
    }

    /** 获取事件描述（抽象方法，由子类实现） */
    public abstract String getEventDescription();

    @Override
    public String toString() {
        return String.format("%s{eventId='%s', aggregateType='%s', aggregateId='%s', version=%d, occurredOn=%s}",
                getClass().getSimpleName(), eventId, aggregateType, aggregateId, version, occurredOn);
    }
}
