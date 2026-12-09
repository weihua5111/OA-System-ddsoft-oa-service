package org.flowengine.infrastructure.im.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.repository.ImDeviceKickPort;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * IM 设备踢出：推送 kick 帧 + 关闭本机匹配的 WS。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImDeviceKickService implements ImDeviceKickPort {

    private final ImDevicePresenceService devicePresenceService;
    private final ImWebSocketSessionRegistry wsRegistry;
    private final ImRealtimePushService realtimePushService;

    /**
     * 踢出指定设备。currentDeviceId 为本机设备（不可踢自己）。
     */
    public Map<String, Object> kick(String userId, String targetDeviceId, String currentDeviceId) {
        if (userId == null || userId.isBlank() || targetDeviceId == null || targetDeviceId.isBlank()) {
            return Map.of("success", false, "error", "参数无效");
        }
        if (currentDeviceId != null && !currentDeviceId.isBlank()
                && currentDeviceId.equals(targetDeviceId)) {
            return Map.of("success", false, "error", "不能踢出当前设备");
        }

        try {
            Map<String, Object> kickMsg = Map.of(
                    "type", "device_kick",
                    "userId", userId,
                    "deviceId", targetDeviceId,
                    "reason", "kicked",
                    "timestamp", System.currentTimeMillis()
            );
            realtimePushService.pushToUser(userId, kickMsg);
            int closed = wsRegistry.closeByDeviceId(userId, targetDeviceId);
            devicePresenceService.unregister(userId, targetDeviceId);

            log.info("[DeviceKick] 踢出设备: userId={}, deviceId={}, closedWs={}",
                    userId, targetDeviceId, closed);
            return Map.of(
                    "success", true,
                    "userId", userId,
                    "deviceId", targetDeviceId,
                    "closedWs", closed,
                    "timestamp", System.currentTimeMillis()
            );
        } catch (Exception e) {
            log.error("[DeviceKick] 踢出失败: userId={}, deviceId={}", userId, targetDeviceId, e);
            return Map.of("success", false, "error", e.getMessage() != null ? e.getMessage() : "kick failed");
        }
    }
}
