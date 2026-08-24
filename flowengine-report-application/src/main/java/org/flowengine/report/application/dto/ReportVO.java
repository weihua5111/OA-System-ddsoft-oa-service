package org.flowengine.report.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 报表 VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "报表信息")
public class ReportVO {

    @Schema(description = "报表ID")
    private String id;

    @Schema(description = "报表名称")
    private String name;

    @Schema(description = "报表描述")
    private String description;

    @Schema(description = "报表类型: TABLE-表格, CHART-图表, DASHBOARD-仪表盘")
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
    private List<ReportParamVO> params;

    @Schema(description = "状态: DRAFT-草稿, PUBLISHED-已发布, ARCHIVED-已归档")
    private String status;

    @Schema(description = "创建者ID")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者ID")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "是否公开")
    private Boolean publicFlag;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "标签")
    private List<String> tags;

    @Schema(description = "收藏数")
    private Integer favoriteCount;

    @Schema(description = "查看数")
    private Integer viewCount;
}