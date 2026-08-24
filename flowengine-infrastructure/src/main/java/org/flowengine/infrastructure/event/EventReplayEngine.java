package org.flowengine.infrastructure.event;

import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.EventStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Event replay engine for reconstructing aggregate state from event stream.
 */
@Service
public class EventReplayEngine {

    private static final Logger log = LoggerFactory.getLogger(EventReplayEngine.class);

    private final EventStore eventStore;
    private final SnapshotManager snapshotManager;

    public EventReplayEngine(EventStore eventStore, SnapshotManager snapshotManager) {
        this.eventStore = eventStore;
        this.snapshotManager = snapshotManager;
    }

    @SuppressWarnings("unchecked")
    public <T extends AggregateRoot<T>> T replay(String aggregateType, Long aggregateId) {
        log.info("Full replay: aggregateType={}, aggregateId={}", aggregateType, aggregateId);

        List<org.flowengine.domain.event.DomainEvent> events = eventStore.getEvents(aggregateId);
        if (events.isEmpty()) {
            return null;
        }

        try {
            T aggregate = (T) events.get(0).getSource().getClass().getDeclaredConstructor().newInstance();
            for (org.flowengine.domain.event.DomainEvent event : events) {
                aggregate.applyEvent(event);
            }
            return aggregate;
        } catch (Exception e) {
            throw new RuntimeException("replay failed", e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T extends AggregateRoot<T>> T replayFromSnapshot(String aggregateType, Long aggregateId) {
        log.info("Incremental replay: aggregateType={}, aggregateId={}", aggregateType, aggregateId);

        Map<String, Object> snapshot = snapshotManager.getSnapshot(aggregateId);
        Long snapshotVersion = snapshot != null ? (Long) snapshot.get("version") : null;

        List<org.flowengine.domain.event.DomainEvent> events;
        if (snapshotVersion != null) {
            events = eventStore.getEventsSinceVersion(aggregateId, snapshotVersion);
        } else {
            events = eventStore.getEvents(aggregateId);
        }

        if (events.isEmpty() && snapshot == null) {
            return null;
        }

        try {
            T aggregate;
            if (snapshot != null) {
                Class<T> clazz = getAggregateClass(aggregateType);
                aggregate = snapshotManager.restoreFromSnapshot(clazz, snapshot);
            } else {
                aggregate = (T) events.get(0).getSource().getClass().getDeclaredConstructor().newInstance();
            }

            for (org.flowengine.domain.event.DomainEvent event : events) {
                aggregate.applyEvent(event);
            }
            return aggregate;
        } catch (Exception e) {
            throw new RuntimeException("incremental replay failed", e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T extends AggregateRoot<T>> Class<T> getAggregateClass(String aggregateType) {
        return switch (aggregateType) {
            case "OaMenu" -> (Class<T>) org.flowengine.domain.model.oa.menu.aggregate.OaMenu.class;
            default -> throw new IllegalArgumentException("unsupported aggregate: " + aggregateType);
        };
    }

    public long repairAll(String aggregateType, OnProgressCallback onProgress) {
        log.warn("Batch repair: aggregateType={}", aggregateType);
        return 0L;
    }

    @FunctionalInterface
    public interface OnProgressCallback {
        void onProgress(long current, long total, String message);
    }
}
