package org.flowengine.meeting.application.vo;

import lombok.Data;

import java.util.List;

/**
 * 出参契约，字段名即前端驼峰契约。
 */
@Data
public class MinutesVO {

    private Long id;
    private Long meetingId;
    private String content;
    private List<?> attachments;
}
