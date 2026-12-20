package org.flowengine.meeting.application.vo;

import lombok.Data;

/**
 * 出参契约，字段名即前端驼峰契约。
 */
@Data
public class ParticipantVO {

    private Long id;
    private Long meetingId;
    private String name;
    private String dept;
    private String role;
    private String reply;
    private Boolean signin;
}
