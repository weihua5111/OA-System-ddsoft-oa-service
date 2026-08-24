package org.flowengine.attendance.domain.model.entity;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 考勤配置实体
 */
@Getter
@Setter
public class AttendanceConfig {

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 是否启用打卡时间限制（0-否 1-是）
     */
    private String limitEnabled;

    /**
     * 打卡提醒时间（分钟）
     */
    private Integer remindMinutes;

    /**
     * 是否启用提醒（0-否 1-是）
     */
    private String remindEnabled;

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