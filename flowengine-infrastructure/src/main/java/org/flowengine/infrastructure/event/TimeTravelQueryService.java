package org.flowengine.infrastructure.event;

import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.EventStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Time-travel query service for reconstructing aggregate state at a historical point in time.
 */
@Service
public class TimeTravelQueryService {

    private static final Logger log = LoggerFactory.getLogger(TimeTravelQueryService.class);

    private final EventStore eventStore;
    private final SnapshotManager snapshotManager;

    public TimeTravelQueryService(EventStore eventStore, SnapshotManager snapshotManager) {
        this.eventStore = eventStore;
        this.snapshotManager = snapshotManager;
    }

    @SuppressWarnings("unchecked")
    public <T extends AggregateRoot<T>> T getStateAt(String aggregateType, Long aggregateId,
                                                     LocalDateTime pointInTime) {
        log.info("time travel: aggregateType={}, aggregateId={}, pointInTime={}",
            aggregateType, aggregateId, pointInTime);

        List<org.flowengine.domain.event.DomainEvent> events = eventStore.getEvents(aggregateId, LocalDateTime.MIN, pointInTime);
        if (events.isEmpty()) {
            log.warn("no events before pointInTime: aggregateType={}, aggregateId={}, pointInTime={}",
                aggregateType, aggregateId, pointInTime);
            return null;
        }

        try {
            Class<T> clazz = getAggregateClass(aggregateType);
            T aggregate = clazz.getDeclaredConstructor().newInstance();

            for (org.flowengine.domain.event.DomainEvent event : events) {
                aggregate.applyEvent(event);
            }

            log.debug("time travel done: aggregateType={}, aggregateId={}, pointInTime={}, eventCount={}",
                aggregateType, aggregateId, pointInTime, events.size());

            return aggregate;
        } catch (Exception e) {
            log.error("time travel failed: aggregateType={}, aggregateId={}, pointInTime={}, error={}",
                aggregateType, aggregateId, pointInTime, e.getMessage());
            throw new RuntimeException("time travel failed", e);
        }
    }

    public List<org.flowengine.domain.event.DomainEvent> getStateHistory(String aggregateType, Long aggregateId,
                                            LocalDateTime from, LocalDateTime to) {
        return eventStore.getEvents(aggregateId, from, to);
    }

    public Map<String, Object> getSnapshotAt(Long aggregateId, LocalDateTime pointInTime) {
        log.info("snapshot: aggregateId={}, pointInTime={}", aggregateId, pointInTime);
        List<org.flowengine.domain.event.DomainEvent> events = eventStore.getEvents(aggregateId, LocalDateTime.MIN, pointInTime);
        if (events.isEmpty()) { return null; }
        return snapshotManager.getSnapshot(aggregateId);
    }

    public long getChangeCountBefore(Long aggregateId, LocalDateTime pointInTime) {
        return eventStore.getEvents(aggregateId, LocalDateTime.MIN, pointInTime).size();
    }

    public List<EventVersionInfo> getVersionHistory(String aggregateType, Long aggregateId) {
        return eventStore.getEvents(aggregateId).stream()
            .map(e -> new EventVersionInfo(e.getVersion(), e.getEventType(),
                LocalDateTime.ofInstant(e.getOccurredOn(), java.time.ZoneId.systemDefault()),
                e.getEventType()))
            .toList();
    }

    public ChangeDiffReport compare(String aggregateType, Long aggregateId, LocalDateTime from, LocalDateTime to) {
        List<org.flowengine.domain.event.DomainEvent> fromEvents = eventStore.getEvents(aggregateId, LocalDateTime.MIN, from);
        List<org.flowengine.domain.event.DomainEvent> toEvents = eventStore.getEvents(aggregateId, LocalDateTime.MIN, to);
        int changedCount = toEvents.size() - fromEvents.size();
        List<org.flowengine.domain.event.DomainEvent> changed = changedCount > 0 ? toEvents.subList(fromEvents.size(), toEvents.size()) : List.of();
        return new ChangeDiffReport(aggregateId, from, to, fromEvents.size(), toEvents.size(),
            changed.size(), changed.stream().map(org.flowengine.domain.event.DomainEvent::getEventType).distinct().toList());
    }

    public List<org.flowengine.domain.event.DomainEvent> getOperationsByUser(String operator, LocalDateTime from, LocalDateTime to) {
        return List.of();
    }

    @SuppressWarnings("unchecked")
    private <T extends AggregateRoot<T>> Class<T> getAggregateClass(String aggregateType) {
        return switch (aggregateType) {
            case "OaMenu" -> (Class<T>) org.flowengine.domain.model.oa.menu.aggregate.OaMenu.class;
            default -> throw new IllegalArgumentException("unsupported aggregate: " + aggregateType);
        };
    }

    public record EventVersionInfo(Long version, String eventType, LocalDateTime occurredAt, String description) {}
    public record ChangeDiffReport(Long aggregateId, LocalDateTime from, LocalDateTime to,
        long fromEventCount, long toEventCount, long changedEventCount, List<String> changedEventTypes) {}
}
