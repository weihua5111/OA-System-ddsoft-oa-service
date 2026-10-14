package org.flowengine.workflow.domain.model.form;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 步骤表单数据源领域模型 - 对应 fe_wf_step_form_datasource 表
 * <p>
 * 字段与 {@code StepFormDataSourcePO} 逐字同名同序。
 * <p>
 * 与 {@code MoreForm}（表单设计本体）不是同一张表：本模型描述"某个步骤的表单字段从哪取数据"
 * （SQL / API / 字典三类来源），MoreForm 描述表单本身的 schema。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StepFormDataSource {

    /** 主键 */
    private Long id;

    /** 数据源ID */
    private String dataSourceId;

    /** 步骤ID */
    private String stepId;

    /** 流程ID */
    private String procId;

    /** 数据源名称 */
    private String name;

    /** 数据源类型: 1-SQL, 2-API, 3-字典 */
    private Integer sourceType;

    /** 数据源SQL/API地址/字典编码 */
    private String sourceValue;

    /** 数据源配置JSON */
    private String sourceConfig;

    /** 是否多选: 0-否, 1-是 */
    private Integer multiple;

    /** 是否必填: 0-否, 1-是 */
    private Integer required;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}
