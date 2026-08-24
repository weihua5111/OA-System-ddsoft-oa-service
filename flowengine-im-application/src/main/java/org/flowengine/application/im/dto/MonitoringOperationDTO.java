package org.flowengine.application.im.dto;

/**
 * IM监控操作响应 DTO
 */
public record MonitoringOperationDTO(
    boolean success,
    String message,
    String operationType,
    String targetUserId
) {}
