package org.flowengine.meeting.application.dto;

/**
 * 入参契约，字段与前端驼峰逐字对齐。
 */
public record ReservationCheckDTO(Long roomId, String date, String start, String end, Long excludeId) {
}
