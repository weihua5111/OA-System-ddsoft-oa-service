package org.flowengine.app.web.domain.vo;

import lombok.Data;

/**
 * 访问监控配置VO
 */
@Data
public class SystemAccessMonitoringConfigVo {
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
    private String createTime;
    private String updateTime;
    private Long tenantId;
}
