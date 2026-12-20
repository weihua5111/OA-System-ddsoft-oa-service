package org.flowengine.meeting.application.dto;

import java.util.List;

/**
 * 入参契约，字段与前端驼峰逐字对齐。
 */
public record ReservationSaveDTO(Long id, Long roomId, String date, String start, String end, String title, String owner, Long ownerId, String dept, List<String> services, String source, Long meetingId, String requestId) {
}
