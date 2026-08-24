package org.flowengine.domain.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * 领域事件发布器
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Component
public class DomainEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(DomainEventPublisher.class);
    private final ApplicationEventPublisher eventPublisher;

    public DomainEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    /**
     * 发布领域事件
     *
     * @param event 领域事件
     */
    public void publish(DomainEvent event) {
        if (event == null) {
            log.warn("尝试发布空领域事件");
            return;
        }
        log.debug("发布领域事件: aggregateType={}, aggregateId={}, eventType={}",
                event.getAggregateType(), event.getAggregateId(), event.getEventType());
        eventPublisher.publishEvent(event);
    }
}
