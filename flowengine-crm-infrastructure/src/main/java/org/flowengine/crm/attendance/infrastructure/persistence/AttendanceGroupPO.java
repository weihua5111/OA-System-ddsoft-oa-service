package org.flowengine.crm.attendance.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 考勤组持久化对象
 */
@Data
@TableName("attendance_group")
public class AttendanceGroupPO {

    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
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