package org.flowengine.meeting.application.vo;

import lombok.Data;

import java.util.List;

/**
 * 出参契约，字段名即前端驼峰契约。
 */
@Data
public class ReservationVO {

    private Long id;
    private Long roomId;
    private String date;
    private String start;
    private String end;
    private String title;
    private String owner;
    private Long ownerId;
    private String dept;
    private List<String> services;
    private String source;
    private Long meetingId;
    private String status;
}
