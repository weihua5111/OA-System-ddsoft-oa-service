package org.flowengine.workflow.domain.model.definition;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 台账列定义领域模型 - 对应 fe_wf_ledger_column 表
 * <p>
 * 字段与 {@code FlowLedgerColumnPO} 逐字同名同序，不做任何改名（含 columnTitle 与 columnName 并存这一历史设计）。
 * <p>
 * 与 {@link FlowLedgerConfig}（fe_wf_ledger_config，一行 = 一份台账配置）不是同一张表：
 * 本模型一行 = 一个列字段定义，通过 configId 外键指向台账配置。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlowLedgerColumn {

    /** 主键 */
    private Long id;

    /** 列ID */
    private String columnId;

    /** 配置ID */
    private String configId;

    /** 字段名 */
    private String fieldName;

    /** 列标题 */
    private String columnTitle;

    /** 列名称（兼容） */
    private String columnName;

    /** 列类型 */
    private String columnType;

    /** 列宽 */
    private Integer columnWidth;

    /** 对齐方式: left, center, right */
    private String align;

    /** 是否必填: 0-否, 1-是 */
    private Integer isRequired;

    /** 是否可排序: 0-否, 1-是 */
    private Integer sortable;

    /** 是否可搜索: 0-否, 1-是 */
    private Integer searchable;

    /** 格式化类型 */
    private String formatter;

    /** 排序号 */
    private Integer sortNo;

    /** 数据来源: flow_property-流程属性, form_field-表单字段 */
    private String dataSource;

    /** 源步骤ID(表单字段来源) */
    private String sourceStepId;

    /** 源表单ID(表单字段来源) */
    private String sourceFormId;

    /** 源表单版本 */
    private Integer sourceFormVersion;

    /** 源字段ID(表单字段来源) */
    private String sourceFieldId;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
