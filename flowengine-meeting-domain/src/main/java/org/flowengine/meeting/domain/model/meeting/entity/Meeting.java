package org.flowengine.meeting.domain.model.meeting.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.meeting.domain.service.MeetingStateMachine;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 会议聚合根。议程/参与人/签到/纪要/任务/日志为聚合内实体，按 meetingId 关联。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class Meeting extends MeetingBaseEntity {

    private String code;
    private String title;
    private String type;
    private String status = MeetingStateMachine.DRAFT;
    private Long roomId;
    private LocalDate useDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private LocalDate deadline;
    private String host;
    private String recorder;
    /** 会议议题简介，创建时录入（区别于 mt_minutes.content 纪要正文）。 */
    private String content;
    private List<String> noticeChannels = new ArrayList<>();
    private Integer remindMinutes = 15;
    private String signinCode;
    private LocalDateTime archivedAt;
}
