package org.flowengine.meeting.application.dto;

import java.util.List;

/**
 * 入参契约，字段与前端驼峰逐字对齐。
 */
public record MeetingSaveDTO(Long id, String title, String type, Long roomId, String date, String start, String end, String deadline, String host, String recorder, String content, List<String> noticeChannels, Integer remindMinutes) {
}
