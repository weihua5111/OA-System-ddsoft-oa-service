package org.flowengine.attendance.domain.model.entity;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 用户每日考勤汇总聚合根
 */
@Getter
@Setter
public class AttendanceDailySummary {

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 考勤日期
     */
    private String checkDate;

    /**
     * 上班打卡时间
     */
    private String checkInTime;

    /**
     * 下班打卡时间
     */
    private String checkOutTime;

    /**
     * 上班打卡状态
     */
    private String checkInStatus;

    /**
     * 下班打卡状态
     */
    private String checkOutStatus;

    /**
     * 考勤地点ID
     */
    private Long locationId;

    /**
     * 考勤组ID
     */
    private Long groupId;

    /**
     * 是否旷工（0-否 1-是）
     */
    private String absent;

    /**
     * 迟到时长（分钟）
     */
    private Integer lateMinutes;

    /**
     * 早退时长（分钟）
     */
    private Integer earlyLeaveMinutes;

    /**
     * 是否完整打卡（0-否 1-是）
     */
    private String completeCheck;

    /**
     * 创建者
     */
    private String createBy;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新者
     */
    private String updateBy;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 删除标志（0-正常 1-删除）
     */
    private String delFlag;
}