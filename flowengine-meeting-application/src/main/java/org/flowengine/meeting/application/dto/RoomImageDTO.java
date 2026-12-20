package org.flowengine.meeting.application.dto;

/**
 * 入参契约，字段与前端驼峰逐字对齐。
 */
public record RoomImageDTO(Long roomId, String name, String url, String kind) {
}
