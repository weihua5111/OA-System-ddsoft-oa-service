package org.flowengine.avue.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20261003-chenweihua：Avue 列候选字段
 * <p>
 * 由表单（或流程步骤表单）的字段元数据转换而来，前端拿到后即可生成 avue column。
 * physicalColumn 是物理表真实列名，prop 是 avue 侧使用的标识——两者分离，
 * 运行时由数据执行器按物理列名查库、按 prop 回吐给前端。
 */
@Data
@Accessors(chain = true)
public class AvueFieldVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** avue column.prop */
    private String prop;

    /** avue column.label */
    private String label;

    /** avue column.type */
    private String columnType;

    /** 物理表列名（f_xxx） */
    private String physicalColumn;

    /** 物理列数据库类型 */
    private String dbType;

    private Boolean required;

    /** form=常规表单字段 flow_step=流程步骤表单字段 system=流程系统列 */
    private String source;

    /** 步骤表单场景下的可见性（来自 fe_wf_form_field_link） */
    private Boolean visible;

    /** 步骤表单场景下的可编辑性 */
    private Boolean editable;
}
