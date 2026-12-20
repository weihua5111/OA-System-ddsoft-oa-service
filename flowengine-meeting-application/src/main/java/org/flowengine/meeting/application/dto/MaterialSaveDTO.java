package org.flowengine.meeting.application.dto;

/**
 * 入参契约，字段与前端驼峰逐字对齐。
 */
public record MaterialSaveDTO(Long meetingId, String name, String category, String role, String uploader, Long size, String url, String fileType) {
}
