package org.flowengine.application.im.service;

import org.flowengine.im.dto.SyncRecordDTO;
import org.flowengine.im.dto.SyncDeviceDTO;
import org.flowengine.im.dto.SyncRequestDTO;
import org.flowengine.im.dto.DeviceRegisterDTO;

import java.util.List;

/**
 * Synchronization application service interface
 * <p>
 * Application layer service for synchronization record and device management
 *
 * @author 陈伟华
 * @date 2026-05-10
 */
public interface ImSyncApplicationService {

    /**
     * Sync data (receive sync request from client)
     */
    SyncRecordDTO syncData(SyncRequestDTO request);

    /**
     * Get sync record history
     */
    List<SyncRecordDTO> getSyncRecordHistory(Long userId, String deviceId, String syncType, int limit);

    /**
     * Get latest sync record
     */
    SyncRecordDTO getLatestSyncRecord(Long userId, String deviceId);

    /**
     * Get user device list
     */
    List<SyncDeviceDTO> getUserDevices(Long userId);

    /**
     * Register device
     */
    SyncDeviceDTO registerDevice(DeviceRegisterDTO request);

    /**
     * Device heartbeat
     */
    void deviceHeartbeat(String deviceId);

    /**
     * Unregister device
     */
    void unregisterDevice(String deviceId);

    /**
     * Get device details
     */
    SyncDeviceDTO getDeviceDetail(String deviceId);
}
