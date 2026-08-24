package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 访问监控配置实体
 */
@Data
@TableName("system_access_monitoring_config")
public class SystemAccessMonitoringConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String effectiveUser;
    private String effectiveDepartment;
    private String effectiveRole;

    private Integer enabled;

    private String monitoringKeywords;
    private Integer contentFiltering;
    private Integer contentMonitoring;
    private Integer smartInterception;
    private Integer contentAnalysis;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    private String createUser;
    private String updateUser;
    private Long tenantId;

    @TableLogic
    private Integer delFlag;
}
