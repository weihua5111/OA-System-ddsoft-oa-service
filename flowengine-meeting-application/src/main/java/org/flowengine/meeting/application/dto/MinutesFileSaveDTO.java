package org.flowengine.meeting.application.dto;

/**
 * 入参契约，字段与前端驼峰逐字对齐。
 */
public record MinutesFileSaveDTO(String name, String url, Long size, String fileType, String uploader) {
}
