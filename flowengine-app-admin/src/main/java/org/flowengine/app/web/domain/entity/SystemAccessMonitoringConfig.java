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

    /** 20261120-chenweihua：映射 is_default 列（迁移 V20261120_02 已补列）——默认行(1)与表格行(0)分行存储，缺该映射无法按行类型读写/过滤 */
    private Integer isDefault;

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
