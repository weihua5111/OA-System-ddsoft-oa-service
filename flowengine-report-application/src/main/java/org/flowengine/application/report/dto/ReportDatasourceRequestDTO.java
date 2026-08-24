package org.flowengine.application.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 报表数据源请求DTO
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Data
@Schema(description = "报表数据源请求DTO")
public class ReportDatasourceRequestDTO {

    @Schema(description = "数据源ID（更新时必填）")
    private Long datasourceId;

    @NotBlank(message = "数据源名称不能为空")
    @Schema(description = "数据源名称")
    private String datasourceName;

    @Schema(description = "数据源编码")
    private String datasourceCode;

    @NotBlank(message = "数据源类型不能为空")
    @Schema(description = "数据源类型")
    private String datasourceType;

    @Schema(description = "数据库连接配置（JSON格式）")
    private String connectionConfig;

    @Schema(description = "连接池配置")
    private String poolConfig;

    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "数据源描述")
    private String description;
}