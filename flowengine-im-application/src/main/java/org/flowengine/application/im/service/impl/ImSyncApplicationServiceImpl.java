package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImSyncApplicationService;
import org.flowengine.im.domain.model.aggregate.ImSyncRecord;
import org.flowengine.im.domain.model.aggregate.ImSyncDevice;
import org.flowengine.im.domain.repository.ImSyncRecordRepository;
import org.flowengine.im.domain.repository.ImSyncDeviceRepository;
import org.flowengine.im.dto.SyncRecordDTO;
import org.flowengine.im.dto.SyncDeviceDTO;
import org.flowengine.im.dto.SyncRequestDTO;
import org.flowengine.im.dto.DeviceRegisterDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Synchronization application service implementation
 *
 * @author 陈伟华
 * @date 2026-05-10
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImSyncApplicationServiceImpl implements ImSyncApplicationService {

    private final ImSyncRecordRepository syncRecordRepository;
    private final ImSyncDeviceRepository syncDeviceRepository;

    @Override
    @Transactional
    public SyncRecordDTO syncData(SyncRequestDTO request) {
        log.info("[Sync] Sync data request: userId={}, deviceId={}, syncType={}",
                request.userId(), request.deviceId(), request.syncType());

        ImSyncRecord record = ImSyncRecord.create(
                request.userId(),
                request.deviceId(),
                request.syncType()
        );
        record.setSessionType(request.sessionType());
        record.setLastSyncMsgId(request.lastSyncMsgId());
        record.setSyncData(request.syncData());
        record.markAsSuccess();

        ImSyncRecord saved = syncRecordRepository.save(record);

        syncDeviceRepository.findByDeviceId(request.deviceId())
                .ifPresent(ImSyncDevice::updateSyncTime);

        return toSyncRecordDTO(saved);
    }

    @Override
    public List<SyncRecordDTO> getSyncRecordHistory(Long userId, String deviceId, String syncType, int limit) {
        log.info("[Sync] Get sync record history: userId={}, deviceId={}, syncType={}, limit={}",
                userId, deviceId, syncType, limit);

        List<ImSyncRecord> records;
        if (deviceId != null && !deviceId.isEmpty()) {
            records = syncRecordRepository.findByUserIdAndDeviceId(userId, deviceId);
        } else if (syncType != null && !syncType.isEmpty()) {
            records = syncRecordRepository.findByUserIdAndSyncType(userId, syncType);
        } else {
            records = syncRecordRepository.findByUserId(userId);
        }

        return records.stream()
                .limit(limit > 0 ? limit : 100)
                .map(this::toSyncRecordDTO)
                .collect(Collectors.toList());
    }

    @Override
    public SyncRecordDTO getLatestSyncRecord(Long userId, String deviceId) {
        log.info("[Sync] Get latest sync record: userId={}, deviceId={}", userId, deviceId);

        return syncRecordRepository.findLatestByUserIdAndDeviceId(userId, deviceId)
                .map(this::toSyncRecordDTO)
                .orElse(null);
    }

    @Override
    public List<SyncDeviceDTO> getUserDevices(Long userId) {
        log.info("[Sync] Get user devices: userId={}", userId);

        return syncDeviceRepository.findByUserId(userId).stream()
                .map(this::toSyncDeviceDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public SyncDeviceDTO registerDevice(DeviceRegisterDTO request) {
        log.info("[Sync] Register device: userId={}, deviceId={}, deviceName={}, deviceType={}",
                request.userId(), request.deviceId(), request.deviceName(), request.deviceType());

        ImSyncDevice device = ImSyncDevice.register(
                request.userId(),
                request.deviceId(),
                request.deviceName(),
                request.deviceType(),
                request.deviceVersion()
        );
        device.setClientIp(request.clientIp());
        device.setOsVersion(request.osVersion());
        device.setAppVersion(request.appVersion());

        ImSyncDevice saved = syncDeviceRepository.save(device);
        return toSyncDeviceDTO(saved);
    }

    @Override
    public void deviceHeartbeat(String deviceId) {
        log.debug("[Sync] Device heartbeat: deviceId={}", deviceId);
        syncDeviceRepository.updateHeartbeat(deviceId);
    }

    @Override
    @Transactional
    public void unregisterDevice(String deviceId) {
        log.info("[Sync] Unregister device: deviceId={}", deviceId);
        syncDeviceRepository.deleteByDeviceId(deviceId);
    }

    @Override
    public SyncDeviceDTO getDeviceDetail(String deviceId) {
        log.info("[Sync] Get device detail: deviceId={}", deviceId);

        return syncDeviceRepository.findByDeviceId(deviceId)
                .map(this::toSyncDeviceDTO)
                .orElse(null);
    }

    private SyncRecordDTO toSyncRecordDTO(ImSyncRecord record) {
        return new SyncRecordDTO(
                record.getSyncId(),
                record.getUserId(),
                record.getDeviceId(),
                record.getSessionType(),
                record.getLastSyncMsgId(),
                record.getLastSyncTime(),
                record.getSyncStatus(),
                record.getSyncType(),
                record.getSyncData(),
                record.getErrorMessage(),
                record.getCreateTime()
        );
    }

    private SyncDeviceDTO toSyncDeviceDTO(ImSyncDevice device) {
        return new SyncDeviceDTO(
                device.getId(),
                device.getDeviceId(),
                device.getUserId(),
                device.getDeviceName(),
                device.getDeviceType(),
                device.getDeviceVersion(),
                device.getLastActiveTime(),
                device.getLastSyncTime(),
                device.getIsOnline(),
                device.getClientIp(),
                device.getOsVersion(),
                device.getAppVersion(),
                device.getCreateTime(),
                device.getUpdateTime()
        );
    }
}
