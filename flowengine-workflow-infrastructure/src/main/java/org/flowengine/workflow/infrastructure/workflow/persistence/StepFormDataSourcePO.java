package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 步骤表单数据源持久化对象 - 对应 flowsvc 的 step_form_data_source 表
 */
@Data
@TableName("fe_wf_step_form_datasource")
public class StepFormDataSourcePO {

    @TableId(type = IdType.ASSIGN_ID)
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
