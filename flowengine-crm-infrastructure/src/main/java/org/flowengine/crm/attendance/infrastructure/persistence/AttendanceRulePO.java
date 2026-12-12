package org.flowengine.crm.attendance.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 考勤规则持久化对象
 */
@Data
@TableName("attendance_rule")
public class AttendanceRulePO {

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 规则名称
     */
    private String ruleName;

    /**
     * 上班时间（如：09:00:00）
     */
    private String workStartTime;

    /**
     * 下班时间（如：18:00:00）
     */
    private String workEndTime;

    /**
     * 允许迟到时间（分钟）
     */
    private Integer lateAllowMinutes;

    /**
     * 允许早退时间（分钟）
     */
    private Integer earlyLeaveAllowMinutes;

    /**
     * 是否启用（0-否 1-是）
     */
    private String enable;

    /**
     * 考勤组ID
     */
    private Long groupId;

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

    /**
     * 备注
     */
    private String remark;
}