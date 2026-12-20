package org.flowengine.meeting.application.vo;

import lombok.Data;

/**
 * 签到页所需的会议简要信息，避免下发全量详情。
 */
@Data
public class MeetingBriefVO {

    private Long id;
    private String title;
    private String date;
    private String start;
    private String end;
    private String host;
    private String status;
}
