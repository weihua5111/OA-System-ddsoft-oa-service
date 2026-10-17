package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImSyncApplicationService;
import org.flowengine.common.result.R;
import org.flowengine.im.dto.SyncRecordDTO;
import org.flowengine.im.dto.SyncDeviceDTO;
import org.flowengine.im.dto.SyncRequestDTO;
import org.flowengine.im.dto.DeviceRegisterDTO;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Synchronization record and device controller
 *
 * @author 陈伟华
 * @date 2026-05-10
 */
@Slf4j
@Tag(name = "IM synchronization", description = "Synchronization record and device management")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/sync")
public class ImSyncController {

    private final ImSyncApplicationService syncService;
    private final ImSecurityUtil securityUtil;

    /**
     * Sync data (receive sync request from client)
     */
    @SaCheckLogin
    @PostMapping(value = "/sync", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Sync data", description = "Receive sync request from client and record sync history")
    public R<SyncRecordDTO> syncData(@RequestBody SyncRequestDTO request) {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail(401, "User not logged in");
            }

            SyncRequestDTO validRequest = new SyncRequestDTO(
                    userId,
                    request.deviceId(),
                    request.sessionType(),
                    request.lastSyncMsgId(),
                    request.syncType(),
                    request.syncData()
            );

            SyncRecordDTO result = syncService.syncData(validRequest);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[Sync] Sync data failed: {}", e.getMessage());
            return R.fail("Sync data failed: " + e.getMessage());
        }
    }

    /**
     * Get sync record history
     */
    @SaCheckLogin
    @GetMapping("/record")
    @Operation(summary = "Get sync record history", description = "Get synchronization record history for user")
    public R<List<SyncRecordDTO>> getSyncRecordHistory(
            @Parameter(description = "Device ID") @RequestParam(required = false) String deviceId,
            @Parameter(description = "Sync type") @RequestParam(required = false) String syncType,
            @Parameter(description = "Limit") @RequestParam(required = false, defaultValue = "100") Integer limit) {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail(401, "User not logged in");
            }

            List<SyncRecordDTO> records = syncService.getSyncRecordHistory(userId, deviceId, syncType, limit);
            return R.ok(records);
        } catch (Exception e) {
            log.error("[Sync] Get sync record history failed: {}", e.getMessage());
            return R.fail("Get sync record history failed");
        }
    }

    /**
     * Get latest sync record
     */
    @SaCheckLogin
    @GetMapping("/record/latest")
    @Operation(summary = "Get latest sync record", description = "Get the latest synchronization record for user and device")
    public R<SyncRecordDTO> getLatestSyncRecord(
            @Parameter(description = "Device ID") @RequestParam String deviceId) {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail(401, "User not logged in");
            }

            SyncRecordDTO record = syncService.getLatestSyncRecord(userId, deviceId);
            if (record == null) {
                return R.ok();
            }
            return R.ok(record);
        } catch (Exception e) {
            log.error("[Sync] Get latest sync record failed: {}", e.getMessage());
            return R.fail("Get latest sync record failed");
        }
    }

    /**
     * Get user device list
     */
    @SaCheckLogin
    @GetMapping("/device")
    @Operation(summary = "Get user devices", description = "Get all synchronization devices for current user")
    public R<List<SyncDeviceDTO>> getUserDevices() {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail(401, "User not logged in");
            }

            List<SyncDeviceDTO> devices = syncService.getUserDevices(userId);
            return R.ok(devices);
        } catch (Exception e) {
            log.error("[Sync] Get user devices failed: {}", e.getMessage());
            return R.fail("Get user devices failed");
        }
    }

    /**
     * Register device
     */
    @SaCheckLogin
    @PostMapping(value = "/device", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Register device", description = "Register a new device for synchronization")
    public R<SyncDeviceDTO> registerDevice(@RequestBody DeviceRegisterDTO request) {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail(401, "User not logged in");
            }

            DeviceRegisterDTO validRequest = new DeviceRegisterDTO(
                    userId,
                    request.deviceId(),
                    request.deviceName(),
                    request.deviceType(),
                    request.deviceVersion(),
                    request.clientIp(),
                    request.osVersion(),
                    request.appVersion()
            );

            SyncDeviceDTO result = syncService.registerDevice(validRequest);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[Sync] Register device failed: {}", e.getMessage());
            return R.fail("Register device failed: " + e.getMessage());
        }
    }

    /**
     * Device heartbeat
     */
    @SaCheckLogin
    @PutMapping("/device/{deviceId}/heartbeat")
    @Operation(summary = "Device heartbeat", description = "Update device last active time")
    public R<Void> deviceHeartbeat(
            @Parameter(description = "Device ID") @PathVariable String deviceId) {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail(401, "User not logged in");
            }

            // 20261016-chenweihua-安全加固：原实现取到 userId 后只把 deviceId 传给 service，没有做归属校验，
            // 任意登录用户都能刷新他人设备心跳。照搬 getDeviceDetail 的归属校验写法，不自造响应码风格。
            SyncDeviceDTO device = syncService.getDeviceDetail(deviceId);
            if (device == null) {
                return R.fail("Device not found");
            }

            if (!userId.equals(device.userId())) {
                return R.fail(403, "Access denied");
            }

            syncService.deviceHeartbeat(deviceId);
            return R.ok();
        } catch (Exception e) {
            log.error("[Sync] Device heartbeat failed: {}", e.getMessage());
            return R.fail("Device heartbeat failed");
        }
    }

    /**
     * Unregister device
     */
    @SaCheckLogin
    @DeleteMapping("/device/{deviceId}")
    @Operation(summary = "Unregister device", description = "Delete/unregister a synchronization device")
    public R<Void> unregisterDevice(
            @Parameter(description = "Device ID") @PathVariable String deviceId) {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail(401, "User not logged in");
            }

            // 20261016-chenweihua-安全加固：原实现取到 userId 后只把 deviceId 传给 service，没有做归属校验，
            // 任意登录用户都能注销他人设备。照搬 getDeviceDetail 的归属校验写法，不自造响应码风格。
            SyncDeviceDTO device = syncService.getDeviceDetail(deviceId);
            if (device == null) {
                return R.fail("Device not found");
            }

            if (!userId.equals(device.userId())) {
                return R.fail(403, "Access denied");
            }

            syncService.unregisterDevice(deviceId);
            return R.ok();
        } catch (Exception e) {
            log.error("[Sync] Unregister device failed: {}", e.getMessage());
            return R.fail("Unregister device failed");
        }
    }

    /**
     * Get device detail
     */
    @SaCheckLogin
    @GetMapping("/device/{deviceId}")
    @Operation(summary = "Get device detail", description = "Get detailed information of a specific device")
    public R<SyncDeviceDTO> getDeviceDetail(
            @Parameter(description = "Device ID") @PathVariable String deviceId) {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail(401, "User not logged in");
            }

            SyncDeviceDTO device = syncService.getDeviceDetail(deviceId);
            if (device == null) {
                return R.fail("Device not found");
            }

            if (!device.userId().equals(userId)) {
                return R.fail(403, "Access denied");
            }

            return R.ok(device);
        } catch (Exception e) {
            log.error("[Sync] Get device detail failed: {}", e.getMessage());
            return R.fail("Get device detail failed");
        }
    }
}
