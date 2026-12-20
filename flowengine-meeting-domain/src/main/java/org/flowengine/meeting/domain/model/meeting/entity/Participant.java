package org.flowengine.meeting.domain.model.meeting.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 参与人。reply 只读（前端无邀请/报名写操作），signin 由签到回写。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class Participant extends MeetingBaseEntity {

    private Long meetingId;
    private String name;
    private String dept;
    private String role = "member";
    private String reply = "pending";
    private Boolean signin = false;
    private Long userId;
    private Long deptId;
}
