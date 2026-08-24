package org.flowengine.report.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报表请求 DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "报表创建/更新请求")
public class ReportRequestDTO {

    @Schema(description = "报表ID (更新时必填)")
    private String id;

    @Schema(description = "报表名称")
    private String name;

    @Schema(description = "报表描述")
    private String description;

    @Schema(description = "报表类型")
    private String type;

    @Schema(description = "数据源ID")
    private String dataSourceId;

    @Schema(description = "SQL查询语句")
    private String sqlQuery;

    @Schema(description = "关联数据集ID")
    private String datasetId;

    @Schema(description = "配置JSON")
    private String configJson;

    @Schema(description = "参数定义")
    private java.util.List<ReportParamVO> params;

    @Schema(description = "是否公开")
    private Boolean publicFlag;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "标签")
    private java.util.List<String> tags;
}