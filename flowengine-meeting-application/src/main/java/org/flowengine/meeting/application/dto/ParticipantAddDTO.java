package org.flowengine.meeting.application.dto;

import java.util.List;

/**
 * 入参契约，字段与前端驼峰逐字对齐。
 */
public record ParticipantAddDTO(Long meetingId, List<ParticipantInput> list) {
}
