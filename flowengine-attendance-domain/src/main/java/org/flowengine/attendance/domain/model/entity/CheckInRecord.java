package org.flowengine.attendance.domain.model.entity;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 打卡记录聚合根
 */
@Getter
@Setter
public class CheckInRecord {

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 考勤地点ID
     */
    private Long locationId;

    /**
     * 考勤规则ID
     */
    private Long ruleId;

    /**
     * 考勤组ID
     */
    private Long groupId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 用户名称
     */
    private String userName;

    /**
     * 部门ID
     */
    private Long deptId;

    /**
     * 部门名称
     */
    private String deptName;

    /**
     * 打卡日期
     */
    private String checkInDate;

    /**
     * 打卡时间
     */
    private String checkInTime;

    /**
     * 打卡类型（1-上班打卡 2-下班打卡）
     */
    private String checkInType;

    /**
     * 打卡类型名称
     */
    private String checkInTypeName;

    /**
     * 考勤状态（正常/迟到/早退/缺勤）
     */
    private String status;

    /**
     * 班次
     */
    private String shiftName;

    /**
     * 迟到/早退时长（分钟）
     */
    private Integer abnormalMinutes;

    /**
     * 数据来源（1-PC 2-手机）
     */
    private String device;

    /**
     * 打卡设备名称
     */
    private String deviceName;

    /**
     * 打卡IP地址
     */
    private String ipAddress;

    /**
     * 实际打卡地点
     */
    private String actualAddress;

    /**
     * 实际打卡经度
     */
    private Double actualLongitude;

    /**
     * 实际打卡纬度
     */
    private Double actualLatitude;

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

    /**
     * 备注
     */
    private String remark;
}