package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 资源告警记录实体
 */
@Data
@Accessors(chain = true)
@TableName("sys_monitor_alert")
public class SysMonitorAlert implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String alertType;
    private String alertName;
    private String severity;
    private String currentValue;
    private String thresholdValue;
    private String message;
    private String details;
    private String resolved;
    private String resolvedBy;
    private LocalDateTime resolvedTime;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    public static final String TYPE_THREAD = "THREAD";
    public static final String TYPE_MEMORY = "MEMORY";
    public static final String TYPE_CONNECTION = "CONNECTION";

    public static final String SEVERITY_LOW = "LOW";
    public static final String SEVERITY_MEDIUM = "MEDIUM";
    public static final String SEVERITY_HIGH = "HIGH";
    public static final String SEVERITY_CRITICAL = "CRITICAL";

    public static final String RESOLVED_NO = "0";
    public static final String RESOLVED_YES = "1";
}
