package org.flowengine.application.im.dto;

/**
 * IM群组快速应用DTO
 */
public record GroupQuickAppDTO(
    String quickAppId,
    String groupId,
    String appName,
    String appIcon,
    String appUrl,
    String appType,
    String appConfig,
    Integer displayOrder,
    Boolean isEnabled
) {}
