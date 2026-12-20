package org.flowengine.meeting.application.vo;

import lombok.Data;

/**
 * 出参契约，字段名即前端驼峰契约。
 */
@Data
public class TaskVO {

    private Long id;
    private Long meetingId;
    private String title;
    private String assignee;
    private String dept;
    private String due;
    private String status;
    private String priority;
    private String source;
    private String description;
    private String doneTime;
}
