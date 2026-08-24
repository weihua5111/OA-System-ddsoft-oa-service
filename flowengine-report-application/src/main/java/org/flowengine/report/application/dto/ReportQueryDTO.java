package org.flowengine.report.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 报表查询 DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
@Schema(description = "报表查询条件")
public class ReportQueryDTO {

    @Schema(description = "关键词搜索")
    private String keyword;

    @Schema(description = "报表类型")
    private String type;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "创建者ID")
    private String createBy;

    @Schema(description = "是否公开")
    private Boolean publicFlag;

    @Schema(description = "页码")
    private Integer pageNum = 1;

    @Schema(description = "每页大小")
    private Integer pageSize = 10;
}