package org.flowengine.application.report.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 报表设计响应DTO
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Data
@Schema(description = "报表设计响应DTO")
public class ReportDesignResponseDTO {

    @Schema(description = "报表ID")
    private Long reportId;

    @Schema(description = "报表名称")
    private String reportName;

    @Schema(description = "报表编码")
    private String reportCode;

    @Schema(description = "分类ID")
    private Long categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "报表类型")
    private String reportType;

    @Schema(description = "报表类型描述")
    private String reportTypeDesc;

    @Schema(description = "报表描述")
    private String description;

    @Schema(description = "报表内容")
    private String content;

    @Schema(description = "报表模板文件路径")
    private String templatePath;

    @Schema(description = "数据源ID")
    private Long datasourceId;

    @Schema(description = "数据源名称")
    private String datasourceName;

    @Schema(description = "数据源类型")
    private String datasourceType;

    @Schema(description = "封面图片URL")
    private String coverImage;

    @Schema(description = "报表状态")
    private String status;

    @Schema(description = "报表状态描述")
    private String statusDesc;

    @Schema(description = "是否公开访问")
    private Boolean isPublic;

    @Schema(description = "访问次数")
    private Long viewCount;

    @Schema(description = "最后访问时间")
    private LocalDateTime lastViewTime;

    @Schema(description = "设计器版本")
    private String designerVersion;

    @Schema(description = "排序号")
    private Integer sortOrder;

    @Schema(description = "创建者ID")
    private Long createBy;

    @Schema(description = "创建者名称")
    private String createByName;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者ID")
    private Long updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}