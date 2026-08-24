package org.flowengine.attendance.application.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 外勤打卡记录响应 DTO
 */
@Data
public class OutsideCheckInRecordResponseDTO {

    private Long id;
    private Long userId;
    private String userName;
    private Long deptId;
    private String deptName;
    private String checkType;
    private String checkTypeName;
    private String checkDate;
    private String checkTime;
    private String locationName;
    private String address;
    private Double longitude;
    private Double latitude;
    private String remark;
    private List<String> attachments;
    private String createTime;
}