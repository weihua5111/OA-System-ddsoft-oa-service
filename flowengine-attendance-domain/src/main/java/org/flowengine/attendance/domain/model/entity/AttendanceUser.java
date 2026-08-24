package org.flowengine.attendance.domain.model.entity;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 考勤用户实体
 */
@Getter
@Setter
public class AttendanceUser {

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 考勤地点ID
     */
    private Long locationId;

    /**
     * 用户类型（1-PC考勤用户 2-自由打卡用户）
     */
    private String userType;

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