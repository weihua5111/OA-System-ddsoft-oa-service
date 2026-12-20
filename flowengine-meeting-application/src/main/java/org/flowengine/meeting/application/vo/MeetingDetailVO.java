package org.flowengine.meeting.application.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 会议详情聚合 VO。子实体一次批量取回组装，禁 N+1。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MeetingDetailVO extends MeetingVO {

    private List<AgendaVO> agenda;
    private List<ParticipantVO> participants;
    private List<SigninVO> signins;
    private List<TaskVO> tasks;
    private List<MeetingLogVO> logs;
    private String minutes;
    private List<?> minutesFiles;
    private ReservationVO reservation;
}
