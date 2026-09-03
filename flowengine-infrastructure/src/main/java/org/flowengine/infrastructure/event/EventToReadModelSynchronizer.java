package org.flowengine.infrastructure.event;

import org.flowengine.domain.event.DomainEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Syncs domain events to read models for CQRS pattern.
 * OaMenu events will be implemented in next phase.
 * User/Role/Dept migrated to flowengine-system.
 */
@Service
public class EventToReadModelSynchronizer {

    private static final Logger log = LoggerFactory.getLogger(EventToReadModelSynchronizer.class);

    private final Map<String, ReadModelUpdater> updaterRegistry = new ConcurrentHashMap<>();

    public EventToReadModelSynchronizer() {
    }

    public void registerUpdater(String eventType, ReadModelUpdater updater) {
        updaterRegistry.put(eventType, updater);
        log.info("Registered updater: eventType={}, updater={}", eventType, updater.getClass().getSimpleName());
    }

    private void registerUpdater(ReadModelUpdater updater) {
        updater.getSupportedEventTypes().forEach(type -> updaterRegistry.put(type, updater));
    }

    @Async("readModelSyncExecutor")
    @EventListener
    public void handleEvent(DomainEvent event) {
        if (event == null) {
            return;
        }

        String eventType = event.getEventType();
        ReadModelUpdater updater = updaterRegistry.get(eventType);

        if (updater == null) {
            log.debug("No updater found for eventType={}", eventType);
            return;
        }

        try {
            log.info("Syncing event to read model: eventType={}, aggregateId={}, aggregateType={}",
                eventType, event.getAggregateId(), event.getAggregateType());

            updater.update(event);

            log.info("Event synced to read model: eventType={}, aggregateId={}",
                eventType, event.getAggregateId());
        } catch (Exception e) {
            log.error("Event sync failed: eventType={}, aggregateId={}, error={}",
                eventType, event.getAggregateId(), e.getMessage());
        }
    }

    public void resync(String aggregateType, Long aggregateId) {
        log.warn("Resyncing read model: aggregateType={}, aggregateId={}", aggregateType, aggregateId);
    }

    public interface ReadModelUpdater {
        List<String> getSupportedEventTypes();
        void update(DomainEvent event);
    }
}
