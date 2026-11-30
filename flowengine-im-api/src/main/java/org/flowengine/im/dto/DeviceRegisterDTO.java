package org.flowengine.im.dto;

/**
 * Device register DTO
 *
 */
public record DeviceRegisterDTO(
    Long userId,
    String deviceId,
    String deviceName,
    String deviceType,
    String deviceVersion,
    String clientIp,
    String osVersion,
    String appVersion
) {
}
