package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.infrastructure.im.config.ImDevicePresenceService;
import org.flowengine.im.domain.repository.ImDeviceKickPort;
import org.flowengine.im.domain.repository.ImDevicePresencePort;
import org.flowengine.im.domain.repository.ImSecurityPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * IM 在线设备 API
 * <p>
 * GET  /fe/im/devices/list
 * POST /fe/im/devices/register
 * POST /fe/im/devices/heartbeat
 * POST /fe/im/devices/kick
 */
@Slf4j
@RestController
@RequestMapping("/fe/im/devices")
@RequiredArgsConstructor
public class ImDeviceController {

    private final ImDevicePresencePort devicePresenceService;
    private final ImDeviceKickPort deviceKickService;
    private final ImSecurityPort securityUtil;

    @SaCheckLogin
    @GetMapping("/list")
    public R<Map<String, Object>> listDevices() {
        String currentUserId = securityUtil.getCurrentUserIdString();
        if (currentUserId == null || currentUserId.isBlank()) {
            return R.fail("未登录");
        }
        List<Map<String, Object>> devices = devicePresenceService.listDevices(currentUserId);
        return R.ok(Map.of(
                "success", true,
                "userId", currentUserId,
                "devices", devices,
                "count", devices.size(),
                "timestamp", System.currentTimeMillis()
        ));
    }

    /**
     * 任意传输通道建连后登记设备（WS/SSE/轮询均可调用）
     */
    @SaCheckLogin
    @PostMapping("/register")
    public R<Map<String, Object>> registerDevice(
            @RequestParam String deviceId,
            @RequestParam(defaultValue = "WEB") String deviceType,
            @RequestParam(required = false) String deviceName) {
        String currentUserId = securityUtil.getCurrentUserIdString();
        if (currentUserId == null || currentUserId.isBlank()) {
            return R.fail("未登录");
        }
        if (deviceId == null || deviceId.isBlank()) {
            return R.fail("deviceId 不能为空");
        }
        devicePresenceService.register(currentUserId, deviceId, deviceType, deviceName);
        return R.ok(Map.of(
                "success", true,
                "userId", currentUserId,
                "deviceId", deviceId,
                "deviceType", ImDevicePresenceService.normalizeType(deviceType),
                "timestamp", System.currentTimeMillis()
        ));
    }

    @SaCheckLogin
    @PostMapping("/heartbeat")
    public R<Map<String, Object>> heartbeatDevice(@RequestParam String deviceId) {
        String currentUserId = securityUtil.getCurrentUserIdString();
        if (currentUserId == null || currentUserId.isBlank()) {
            return R.fail("未登录");
        }
        devicePresenceService.refresh(currentUserId, deviceId);
        return R.ok(Map.of("success", true, "deviceId", deviceId, "timestamp", System.currentTimeMillis()));
    }

    @SaCheckLogin
    @PostMapping("/kick")
    public R<Map<String, Object>> kickDevice(
            @RequestParam String deviceId,
            @RequestParam(required = false) String currentDeviceId) {
        String currentUserId = securityUtil.getCurrentUserIdString();
        if (currentUserId == null || currentUserId.isBlank()) {
            return R.fail("未登录");
        }
        // 踢出结果里的 success=false（如「不能踢出当前设备」）属于业务提示，
        // 仍用成功码包裹，好让前端取到 error 文案自行提示，不再触发全局错误弹窗
        return R.ok(deviceKickService.kick(currentUserId, deviceId, currentDeviceId));
    }
}
