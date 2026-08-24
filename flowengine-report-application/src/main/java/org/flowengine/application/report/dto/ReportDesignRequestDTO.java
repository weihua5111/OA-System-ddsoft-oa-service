package org.flowengine.application.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 报表设计请求DTO
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Data
@Schema(description = "报表设计请求DTO")
public class ReportDesignRequestDTO {

    @Schema(description = "报表ID（更新时必填）")
    private Long reportId;

    @NotBlank(message = "报表名称不能为空")
    @Schema(description = "报表名称")
    private String reportName;

    @NotBlank(message = "报表编码不能为空")
    @Schema(description = "报表编码")
    private String reportCode;

    @NotNull(message = "报表分类不能为空")
    @Schema(description = "报表分类ID")
    private Long categoryId;

    @Schema(description = "报表类型：TABLE-表格报表 CHART-图表报表 MIXED-混合报表")
    private String reportType;

    @Schema(description = "报表描述")
    private String description;

    @Schema(description = "报表内容（JSON格式）")
    private String content;

    @Schema(description = "报表模板文件路径")
    private String templatePath;

    @Schema(description = "数据源ID")
    private Long datasourceId;

    @Schema(description = "数据源类型")
    private String datasourceType;

    @Schema(description = "数据源配置（JSON格式）")
    private String datasourceConfig;

    @Schema(description = "封面图片URL")
    private String coverImage;

    @Schema(description = "是否公开访问")
    private Boolean isPublic;

    @Schema(description = "访问权限配置（JSON格式）")
    private String permissionConfig;

    @Schema(description = "设计器版本")
    private String designerVersion;

    @Schema(description = "扩展配置（JSON格式）")
    private String extendConfig;

    @Schema(description = "排序号")
    private Integer sortOrder;
}