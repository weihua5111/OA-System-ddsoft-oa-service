package org.flowengine.attendance.application.dto;

import lombok.Data;

/**
 * 考勤统计响应 DTO
 */
@Data
public class AttendanceStatisticsResponseDTO {

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 用户名
     */
    private String userName;

    /**
     * 应到天数
     */
    private Integer shouldAttendDays;

    /**
     * 实到天数
     */
    private Integer actualAttendDays;

    /**
     * 正常天数
     */
    private Integer normalDays;

    /**
     * 迟到天数
     */
    private Integer lateDays;

    /**
     * 早退天数
     */
    private Integer earlyLeaveDays;

    /**
     * 缺勤天数
     */
    private Integer absentDays;

    /**
     * 迟到总时长（分钟）
     */
    private Integer totalLateMinutes;

    /**
     * 早退总时长（分钟）
     */
    private Integer totalEarlyLeaveMinutes;

    /**
     * 出差天数
     */
    private Integer businessTripDays;

    /**
     * 外勤天数
     */
    private Integer outsideDays;

    /**
     * 请假天数
     */
    private Integer leaveDays;
}