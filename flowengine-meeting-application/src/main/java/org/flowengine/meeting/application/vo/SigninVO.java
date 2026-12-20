package org.flowengine.meeting.application.vo;

import lombok.Data;

/**
 * 出参契约，字段名即前端驼峰契约。
 */
@Data
public class SigninVO {

    private Long id;
    private Long meetingId;
    private String name;
    private String dept;
    private String time;
    private String type;
}
