package org.flowengine.meeting.application.vo;

import lombok.Data;

import java.util.List;

/**
 * 会议列表项。列表/卡片/日历三视图共用。
 */
@Data
public class MeetingVO {

    private Long id;
    private String code;
    private String title;
    private String type;
    private String status;
    private Long roomId;
    private String date;
    private String start;
    private String end;
    private String deadline;
    private String host;
    private String recorder;
    private String content;
    private List<String> noticeChannels;
    private Integer remindMinutes;
    private String signinCode;
    private Integer attachments;
    private String archivedAt;
    private String createdAt;
}
