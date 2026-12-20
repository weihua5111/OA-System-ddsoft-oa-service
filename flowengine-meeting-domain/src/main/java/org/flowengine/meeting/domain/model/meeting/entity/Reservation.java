package org.flowengine.meeting.domain.model.meeting.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 占用/预定聚合根，是全模块唯一的时段占用真相源。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class Reservation extends MeetingBaseEntity {

    private Long roomId;
    private LocalDate useDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String title;
    private String owner;
    private Long ownerId;
    private String dept;
    private List<String> services = new ArrayList<>();
    private String source;
    private Long meetingId;
    private String status;
    private String requestId;
}
