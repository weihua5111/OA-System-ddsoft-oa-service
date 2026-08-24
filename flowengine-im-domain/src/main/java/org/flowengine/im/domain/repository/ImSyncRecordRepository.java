package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImSyncRecord;

import java.util.List;
import java.util.Optional;

/**
 * Synchronization record repository interface
 * <p>
 * Domain layer repository interface for ImSyncRecord aggregate
 *
 * @author 陈伟华
 * @date 2026-05-10
 */
public interface ImSyncRecordRepository {

    /**
     * Save synchronization record
     */
    ImSyncRecord save(ImSyncRecord record);

    /**
     * Find by sync ID
     */
    Optional<ImSyncRecord> findById(Long syncId);

    /**
     * Find latest sync record by user ID and device ID
     */
    Optional<ImSyncRecord> findLatestByUserIdAndDeviceId(Long userId, String deviceId);

    /**
     * Find all sync records by user ID
     */
    List<ImSyncRecord> findByUserId(Long userId);

    /**
     * Find sync records by user ID and sync type
     */
    List<ImSyncRecord> findByUserIdAndSyncType(Long userId, String syncType);

    /**
     * Find sync records by user ID and device ID
     */
    List<ImSyncRecord> findByUserIdAndDeviceId(Long userId, String deviceId);

    /**
     * Delete sync record by ID
     */
    void deleteById(Long syncId);

    /**
     * Delete old sync records (retention policy)
     */
    int deleteOldRecords(int retentionDays);
}
