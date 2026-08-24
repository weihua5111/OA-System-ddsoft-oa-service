package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImSyncDevice;

import java.util.List;
import java.util.Optional;

/**
 * Synchronization device repository interface
 * <p>
 * Domain layer repository interface for ImSyncDevice aggregate
 *
 * @author 陈伟华
 * @date 2026-05-10
 */
public interface ImSyncDeviceRepository {

    /**
     * Save device
     */
    ImSyncDevice save(ImSyncDevice device);

    /**
     * Find by device ID
     */
    Optional<ImSyncDevice> findByDeviceId(String deviceId);

    /**
     * Find by user ID
     */
    List<ImSyncDevice> findByUserId(Long userId);

    /**
     * Find by user ID and device ID
     */
    Optional<ImSyncDevice> findByUserIdAndDeviceId(Long userId, String deviceId);

    /**
     * Update device heartbeat
     */
    void updateHeartbeat(String deviceId);

    /**
     * Mark device as offline
     */
    void markOffline(String deviceId);

    /**
     * Delete device by device ID
     */
    void deleteByDeviceId(String deviceId);

    /**
     * Count online devices by user ID
     */
    int countOnlineByUserId(Long userId);

    /**
     * Mark all user devices offline
     */
    void markAllOffline(Long userId);
}
