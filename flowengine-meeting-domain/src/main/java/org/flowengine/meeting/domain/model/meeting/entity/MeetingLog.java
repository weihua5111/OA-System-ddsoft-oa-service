package org.flowengine.meeting.domain.model.meeting.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 操作日志，append-only。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MeetingLog extends MeetingBaseEntity {

    private Long meetingId;
    private String action;
    private String operator;
    private String detail;
}
