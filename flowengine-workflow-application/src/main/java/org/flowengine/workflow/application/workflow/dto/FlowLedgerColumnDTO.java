package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 台账列DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "台账列")
public class FlowLedgerColumnDTO {
    @Schema(description = "列ID")
    private String columnId;

    @Schema(description = "配置ID")
    private String configId;

    @Schema(description = "字段名")
    private String fieldName;

    @Schema(description = "列标题")
    private String columnTitle;

    @Schema(description = "列宽")
    private Integer columnWidth;

    @Schema(description = "对齐方式")
    private String align;

    @Schema(description = "是否可排序")
    private Integer sortable;

    @Schema(description = "是否可搜索")
    private Integer searchable;

    @Schema(description = "格式化类型")
    private String formatter;

    @Schema(description = "排序号")
    private Integer sortNo;

    @Schema(description = "数据来源: flow_property-流程属性, form_field-表单字段")
    private String dataSource;

    @Schema(description = "流程属性key")
    private String propertyKey;

    @Schema(description = "源步骤ID")
    private String sourceStepId;

    @Schema(description = "源表单ID")
    private String sourceFormId;

    @Schema(description = "源表单版本")
    private Integer sourceFormVersion;

    @Schema(description = "源字段ID")
    private String sourceFieldId;
}