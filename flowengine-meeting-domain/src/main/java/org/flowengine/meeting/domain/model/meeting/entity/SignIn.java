package org.flowengine.meeting.domain.model.meeting.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalTime;

/**
 * 签到记录。按 (meetingId, name) 唯一去重。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SignIn extends MeetingBaseEntity {

    private Long meetingId;
    private String name;
    private String dept;
    private LocalTime signinTime;
    private String type;
}
