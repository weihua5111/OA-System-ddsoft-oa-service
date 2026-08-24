package org.flowengine.application.im.dto;

/**
 * IM监控检查响应 DTO
 */
public record MonitoringCheckDTO(
    String targetUserId,
    boolean isMonitoring
) {}
