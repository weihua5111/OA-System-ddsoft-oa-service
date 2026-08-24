package org.flowengine.app.web.domain.bo;

import lombok.Data;

/**
 * 访问监控配置BO
 */
@Data
public class SystemAccessMonitoringConfigBo {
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
    private Integer pageNum;
    private Integer pageSize;
}
