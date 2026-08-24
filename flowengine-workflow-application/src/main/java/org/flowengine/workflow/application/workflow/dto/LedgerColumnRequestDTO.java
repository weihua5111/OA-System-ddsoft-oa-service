package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 前端兼容的台账列配置保存请求
 */
@Data
@Schema(description = "前端兼容台账列配置保存请求")
public class LedgerColumnRequestDTO {
    @Schema(description = "列ID")
    private String columnId;

    @Schema(description = "列名称")
    private String columnName;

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

    @Schema(description = "是否可搜索: 1-是, 0-否")
    private Integer searchable;

    @Schema(description = "排序号")
    private Integer sortOrder;

    /**
     * 转换为 FlowLedgerColumnDTO
     */
    public FlowLedgerColumnDTO toColumnDTO() {
        FlowLedgerColumnDTO dto = new FlowLedgerColumnDTO();
        dto.setColumnId(this.columnId);
        dto.setColumnTitle(this.columnName);
        dto.setFieldName(this.sourceFieldId);
        dto.setDataSource(this.dataSource);
        dto.setPropertyKey(this.propertyKey);
        dto.setSourceStepId(this.sourceStepId);
        dto.setSourceFormId(this.sourceFormId);
        dto.setSourceFormVersion(this.sourceFormVersion);
        dto.setSourceFieldId(this.sourceFieldId);
        dto.setSearchable(this.searchable);
        dto.setSortNo(this.sortOrder);
        return dto;
    }
}
