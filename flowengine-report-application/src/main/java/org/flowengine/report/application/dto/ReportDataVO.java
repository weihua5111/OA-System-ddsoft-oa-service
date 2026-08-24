package org.flowengine.report.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 报表执行结果 VO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "报表执行结果")
public class ReportDataVO {

    @Schema(description = "报表ID")
    private String reportId;

    @Schema(description = "数据列定义")
    private List<ColumnDefinition> columns;

    @Schema(description = "数据行")
    private List<Map<String, Object>> rows;

    @Schema(description = "总行数")
    private Long totalRows;

    @Schema(description = "执行耗时(ms)")
    private Long executionTime;

    @Schema(description = "执行时间")
    private java.time.LocalDateTime executeTime;

    @Schema(description = "缓存标识")
    private Boolean fromCache;

    @Schema(description = "缓存过期时间")
    private java.time.LocalDateTime cacheExpireTime;

    @Data
    @Schema(description = "列定义")
    public static class ColumnDefinition {
        @Schema(description = "列名")
        private String name;
        @Schema(description = "列标题")
        private String title;
        @Schema(description = "数据类型")
        private String dataType;
        @Schema(description = "是否可排序")
        private Boolean sortable;
        @Schema(description = "是否可筛选")
        private Boolean filterable;
    }
}