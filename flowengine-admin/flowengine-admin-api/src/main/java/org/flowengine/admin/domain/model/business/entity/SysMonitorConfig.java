package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 系统监控配置实体
 * 迁移自: jeespring monitor/Monitor
 */
@Data
@Accessors(chain = true)
@TableName("sys_monitor_config")
public class SysMonitorConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String cpuThreshold;
    private String jvmThreshold;
    private String ramThreshold;
    private Integer threadThreshold;
    private String email;
    private String enabled;
    private String autoCleanup;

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

    private String remark;

    public static final String ENABLED = "1";
    public static final String DISABLED = "0";
}
