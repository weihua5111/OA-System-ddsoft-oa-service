package org.flowengine.domain.model.report.entity;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

/**
 * 报表数据源配置实体
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReportDatasource {

    private Long datasourceId;

    @NotBlank(message = "数据源名称不能为空")
    private String datasourceName;

    private String datasourceCode;

    private String datasourceType;

    private String connectionConfig;

    private String poolConfig;

    private Boolean enabled;

    private String testResult;

    private LocalDateTime lastTestTime;

    private String description;

    private Integer reportCount;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    private Boolean delFlag;

    private Long tenantId;

    public boolean isAvailable() {
        return Boolean.TRUE.equals(enabled) && "SUCCESS".equals(testResult);
    }

    public boolean isDatabaseType() {
        return datasourceType != null && 
               (datasourceType.equals("MYSQL") || 
                datasourceType.equals("POSTGRESQL") ||
                datasourceType.equals("ORACLE") ||
                datasourceType.equals("SQLSERVER"));
    }
}