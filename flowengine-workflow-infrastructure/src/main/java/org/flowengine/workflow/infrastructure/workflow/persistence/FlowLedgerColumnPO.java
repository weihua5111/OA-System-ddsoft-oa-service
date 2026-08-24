package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 台账列配置持久化对象 - 对应 flowsvc 的 flow_ledger_column 表
 */
@Data
@TableName("fe_wf_ledger_column")
public class FlowLedgerColumnPO {

    @TableId(type = IdType.ASSIGN_ID)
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
