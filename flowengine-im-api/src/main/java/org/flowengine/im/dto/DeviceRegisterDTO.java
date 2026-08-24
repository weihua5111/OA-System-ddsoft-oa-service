package org.flowengine.im.dto;

/**
 * Device register DTO
 *
 * @author 陈伟华
 * @date 2026-05-10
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
