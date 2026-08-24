package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 台账列配置DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "台账列配置")
public class LedgerColumnDTO {
    /** 字段名 */
    @Schema(description = "字段名")
    private String fieldName;

    /** 列标题 */
    @Schema(description = "列标题")
    private String columnTitle;

    /** 列宽 */
    @Schema(description = "列宽")
    private Integer columnWidth;

    /** 对齐方式 */
    @Schema(description = "对齐方式")
    private String align;

    /** 是否可排序 */
    @Schema(description = "是否可排序")
    private Boolean sortable;

    /** 是否可搜索 */
    @Schema(description = "是否可搜索")
    private Boolean searchable;

    /** 格式化类型 */
    @Schema(description = "格式化类型")
    private String formatter;
}
