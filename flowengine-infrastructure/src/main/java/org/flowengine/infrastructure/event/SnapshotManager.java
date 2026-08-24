package org.flowengine.infrastructure.event;

import cn.hutool.core.bean.BeanUtil;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.EventStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Snapshot manager for event sourcing optimization.
 */
@Service
public class SnapshotManager {

    private static final Logger log = LoggerFactory.getLogger(SnapshotManager.class);
    private static final int DEFAULT_SNAPSHOT_INTERVAL = 100;
    private final Map<String, Integer> snapshotIntervalMap = new ConcurrentHashMap<>();

    public boolean shouldTakeSnapshot(String aggregateType, Long currentVersion) {
        int interval = getSnapshotInterval(aggregateType);
        return currentVersion > 0 && currentVersion % interval == 0;
    }

    public int getSnapshotInterval(String aggregateType) {
        return snapshotIntervalMap.getOrDefault(aggregateType, DEFAULT_SNAPSHOT_INTERVAL);
    }

    public void setSnapshotInterval(String aggregateType, int interval) {
        if (interval < 10) {
            throw new IllegalArgumentException("interval too small");
        }
        snapshotIntervalMap.put(aggregateType, interval);
    }

    public <T extends AggregateRoot<T>> Map<String, Object> createSnapshot(T aggregate) {
        if (aggregate == null) {
            throw new IllegalArgumentException("aggregate cannot be null");
        }
        Map<String, Object> snapshotData = BeanUtil.beanToMap(aggregate);
        snapshotData.remove("uncommittedEvents");
        return snapshotData;
    }

    @SuppressWarnings("unchecked")
    public <T extends AggregateRoot<T>> T restoreFromSnapshot(Class<T> aggregateType, Map<String, Object> snapshotData) {
        if (snapshotData == null || snapshotData.isEmpty()) {
            throw new IllegalArgumentException("snapshot data cannot be null or empty");
        }
        try {
            T aggregate = aggregateType.getDeclaredConstructor().newInstance();
            // Use reflection to call BeanUtil.mapToBean to avoid generic type inference issues
            var method = BeanUtil.class.getMethod("mapToBean", Map.class, Object.class, boolean.class);
            method.invoke(null, snapshotData, aggregate, false);
            return aggregate;
        } catch (Exception e) {
            throw new RuntimeException("restore failed", e);
        }
    }

    public Map<String, Object> getSnapshot(Long aggregateId) {
        // Snapshot retrieval delegated to infrastructure EventStore implementation
        return null;
    }

    public Long calculateSnapshotVersion(Long currentVersion, int interval) {
        if (currentVersion == null || currentVersion < interval) {
            return null;
        }
        return (currentVersion / interval) * interval;
    }

    public Long getReplayStartVersion(Long currentVersion, Long snapshotVersion) {
        return snapshotVersion != null ? snapshotVersion : 0L;
    }

    public void cleanupOldSnapshots(int keepCount) {
        if (keepCount < 1) {
            throw new IllegalArgumentException("keepCount too small");
        }
    }
}
