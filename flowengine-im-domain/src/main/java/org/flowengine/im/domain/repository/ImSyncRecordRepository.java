package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImSyncRecord;

import java.util.List;
import java.util.Optional;

/**
 * Synchronization record repository interface
 * <p>
 * Domain layer repository interface for ImSyncRecord aggregate
 *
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
     * Delete sync records by user ID (string form as stored) and device ID.
     *
     * <p>第二十波 im9 新增：ImCloudSyncService.deleteSyncRecord 原直连
     * infrastructure 的 ImSyncRecordMapper.deleteByUserIdAndDeviceId
     * （userId 为字符串入参，口径与 selectByUserId 的 Long 解析刻意不同），
     * 端口化后由 ImSyncRecordRepositoryImpl 原样委托同一 Mapper 方法。</p>
     */
    void deleteByUserIdAndDeviceId(String userId, String deviceId);

    /**
     * Delete old sync records (retention policy)
     */
    int deleteOldRecords(int retentionDays);
}
