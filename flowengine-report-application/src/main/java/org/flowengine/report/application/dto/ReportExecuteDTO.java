package org.flowengine.report.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Map;

/**
 * 报表执行请求 DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "报表执行参数")
public class ReportExecuteDTO {

    @Schema(description = "参数值映射")
    private Map<String, Object> paramValues;

    @Schema(description = "分页页码")
    private Integer pageNum = 1;

    @Schema(description = "分页大小")
    private Integer pageSize = 100;

    @Schema(description = "排序字段")
    private String sortField;

    @Schema(description = "排序方向: ASC, DESC")
    private String sortOrder;

    @Schema(description = "是否强制刷新缓存")
    private Boolean forceRefresh = false;
}