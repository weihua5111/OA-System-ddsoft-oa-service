package org.flowengine.crm.attendance.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 每日考勤汇总持久化对象
 */
@Data
@TableName("attendance_daily_summary")
public class AttendanceDailySummaryPO {

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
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
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新者
     */
    private String updateBy;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 删除标志（0-正常 1-删除）
     */
    @TableLogic
    private String delFlag;
}