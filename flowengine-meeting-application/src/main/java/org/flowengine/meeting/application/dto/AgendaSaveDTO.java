package org.flowengine.meeting.application.dto;

/**
 * 入参契约，字段与前端驼峰逐字对齐。
 */
public record AgendaSaveDTO(Long meetingId, Long id, Integer sort, String title, String speaker, String dept, Integer minutes, String conclusion, Boolean done, Object files) {
}
