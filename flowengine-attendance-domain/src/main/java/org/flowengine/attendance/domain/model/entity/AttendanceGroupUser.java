package org.flowengine.attendance.domain.model.entity;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 考勤组用户关联实体
 */
@Getter
@Setter
public class AttendanceGroupUser {

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 考勤组UUID
     */
    private String uuid;

    /**
     * 用户ID
     */
    private Long userId;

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