package org.flowengine.im.dto;

import java.time.LocalDateTime;

/**
 * Synchronization device DTO
 *
 * @author 陈伟华
 * @date 2026-05-10
 */
public record SyncDeviceDTO(
    Long id,
    String deviceId,
    Long userId,
    String deviceName,
    String deviceType,
    String deviceVersion,
    LocalDateTime lastActiveTime,
    LocalDateTime lastSyncTime,
    Boolean isOnline,
    String clientIp,
    String osVersion,
    String appVersion,
    LocalDateTime createTime,
    LocalDateTime updateTime
) {
}
