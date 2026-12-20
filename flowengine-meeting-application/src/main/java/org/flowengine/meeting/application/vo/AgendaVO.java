package org.flowengine.meeting.application.vo;

import lombok.Data;

import java.util.List;

/**
 * 出参契约，字段名即前端驼峰契约。
 */
@Data
public class AgendaVO {

    private Long id;
    private Long meetingId;
    private Integer sort;
    private String title;
    private String speaker;
    private String dept;
    private Integer minutes;
    private String conclusion;
    private Boolean done;
    private List<?> files;
}
