package org.flowengine.meeting.application.dto;

/**
 * 入参契约，字段与前端驼峰逐字对齐。
 */
public record TaskSaveDTO(Long meetingId, String title, String assignee, String dept, String due, String status, String priority, String source, String description, String externalTaskId) {
}
