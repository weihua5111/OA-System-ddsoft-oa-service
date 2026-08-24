package org.flowengine.attendance.domain.model.entity;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 考勤组实体
 */
@Getter
@Setter
public class AttendanceGroup {

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 考勤组名称
     */
    private String groupName;

    /**
     * UUID（用于关联时间段）
     */
    private String uuid;

    /**
     * 开始时间（如：09:00:00）
     */
    private String startTime;

    /**
     * 结束时间（如：18:00:00）
     */
    private String endTime;

    /**
     * 是否启用（0-否 1-是）
     */
    private String enable;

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