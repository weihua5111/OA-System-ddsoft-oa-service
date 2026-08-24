package org.flowengine.application.im.dto;

/**
 * IM监控会话列表响应 DTO
 */
public record MonitoringSessionListDTO(
    int totalCount,
    java.util.List<MonitoringSessionDTO> sessions
) {}
