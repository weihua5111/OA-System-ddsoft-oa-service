package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.im.config.ImDeviceKickService;
import org.flowengine.infrastructure.im.config.ImDevicePresenceService;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * IM 在线设备 API
 * <p>
 * GET  /fe/im/devices/list
 * POST /fe/im/devices/kick
 */
@Slf4j
@RestController
@RequestMapping("/fe/im/devices")
@RequiredArgsConstructor
public class ImDeviceController {

    private final ImDevicePresenceService devicePresenceService;
    private final ImDeviceKickService deviceKickService;
    private final ImSecurityUtil securityUtil;

    @SaCheckLogin
    @GetMapping("/list")
    public Map<String, Object> listDevices() {
        String currentUserId = securityUtil.getCurrentUserIdString();
        if (currentUserId == null || currentUserId.isBlank()) {
            return Map.of("success", false, "error", "未登录");
        }
        List<Map<String, Object>> devices = devicePresenceService.listDevices(currentUserId);
        return Map.of(
                "success", true,
                "userId", currentUserId,
                "devices", devices,
                "count", devices.size(),
                "timestamp", System.currentTimeMillis()
        );
    }

    /**
     * 任意传输通道建连后登记设备（WS/SSE/轮询均可调用）
     */
    @SaCheckLogin
    @PostMapping("/register")
    public Map<String, Object> registerDevice(
            @RequestParam String deviceId,
            @RequestParam(defaultValue = "WEB") String deviceType,
            @RequestParam(required = false) String deviceName) {
        String currentUserId = securityUtil.getCurrentUserIdString();
        if (currentUserId == null || currentUserId.isBlank()) {
            return Map.of("success", false, "error", "未登录");
        }
        if (deviceId == null || deviceId.isBlank()) {
            return Map.of("success", false, "error", "deviceId 不能为空");
        }
        devicePresenceService.register(currentUserId, deviceId, deviceType, deviceName);
        return Map.of(
                "success", true,
                "userId", currentUserId,
                "deviceId", deviceId,
                "deviceType", ImDevicePresenceService.normalizeType(deviceType),
                "timestamp", System.currentTimeMillis()
        );
    }

    @SaCheckLogin
    @PostMapping("/heartbeat")
    public Map<String, Object> heartbeatDevice(@RequestParam String deviceId) {
        String currentUserId = securityUtil.getCurrentUserIdString();
        if (currentUserId == null || currentUserId.isBlank()) {
            return Map.of("success", false, "error", "未登录");
        }
        devicePresenceService.refresh(currentUserId, deviceId);
        return Map.of("success", true, "deviceId", deviceId, "timestamp", System.currentTimeMillis());
    }

    @SaCheckLogin
    @PostMapping("/kick")
    public Map<String, Object> kickDevice(
            @RequestParam String deviceId,
            @RequestParam(required = false) String currentDeviceId) {
        String currentUserId = securityUtil.getCurrentUserIdString();
        if (currentUserId == null || currentUserId.isBlank()) {
            return Map.of("success", false, "error", "未登录");
        }
        return deviceKickService.kick(currentUserId, deviceId, currentDeviceId);
    }
}
