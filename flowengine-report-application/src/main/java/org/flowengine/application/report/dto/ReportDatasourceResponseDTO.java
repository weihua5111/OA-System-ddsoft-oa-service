package org.flowengine.application.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 报表数据源响应DTO
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Data
@Schema(description = "报表数据源响应DTO")
public class ReportDatasourceResponseDTO {

    @Schema(description = "数据源ID")
    private Long datasourceId;

    @Schema(description = "数据源名称")
    private String datasourceName;

    @Schema(description = "数据源编码")
    private String datasourceCode;

    @Schema(description = "数据源类型")
    private String datasourceType;

    @Schema(description = "数据源类型描述")
    private String datasourceTypeDesc;

    @Schema(description = "连接配置（脱敏）")
    private String connectionConfigMasked;

    @Schema(description = "是否启用")
    private Boolean enabled;

    @Schema(description = "连接测试结果")
    private String testResult;

    @Schema(description = "最后测试时间")
    private LocalDateTime lastTestTime;

    @Schema(description = "数据源描述")
    private String description;

    @Schema(description = "使用该数据源的报表数量")
    private Integer reportCount;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}