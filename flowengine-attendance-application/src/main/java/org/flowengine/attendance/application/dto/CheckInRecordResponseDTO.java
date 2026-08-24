package org.flowengine.attendance.application.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 打卡记录响应 DTO
 */
@Data
public class CheckInRecordResponseDTO {

    private Long id;
    private Long userId;
    private String userName;
    private Long deptId;
    private String deptName;
    private String checkInDate;
    private String checkInTime;
    private String checkInType;
    private String checkInTypeName;
    private String status;
    private String shiftName;
    private Integer abnormalMinutes;
    private String device;
    private String deviceName;
    private String ipAddress;
    private String actualAddress;
    private Double actualLongitude;
    private Double actualLatitude;
    private String createTime;
}