package org.flowengine.attendance.application.dto;

import lombok.Data;

/**
 * 考勤地点响应 DTO
 */
@Data
public class AttendanceLocationResponseDTO {

    private Long id;
    private String locName;
    private String address;
    private Double longitude;
    private Double latitude;
    private Integer checkRadius;
    private String allowOutside;
    private String createTime;
    private String updateTime;
}