package org.flowengine.crm.attendance.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 考勤配置持久化对象
 */
@Data
@TableName("attendance_config")
public class AttendanceConfigPO {

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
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