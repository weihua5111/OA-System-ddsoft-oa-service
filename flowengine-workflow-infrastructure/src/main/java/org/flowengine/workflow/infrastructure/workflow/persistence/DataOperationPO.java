package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 数据操作配置持久化对象 - 对应 fe_wf_data_operation 表
 * 支持多种数据操作类型：UPDATE_FIELD, SET_VARIABLE, CALL_API, EXECUTE_SQL 等
 */
@Data
@TableName("fe_wf_data_operation")
public class DataOperationPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程定义ID */
    @TableField("definition_id")
    private String definitionId;

    /** 步骤ID（可选，用于步骤级操作） */
    @TableField("step_id")
    private String stepId;

    /** 流程实例ID（运行时使用） */
    @TableField("proc_id")
    private String procId;

    /** 操作名称 */
    @TableField("operation_name")
    private String operationName;

    /** 操作类型: UPDATE_FIELD-更新字段, SET_VARIABLE-设置变量, CALL_API-调用API, EXECUTE_SQL-执行SQL */
    @TableField("operation_type")
    private String operationType;

    /** 目标表名 */
    @TableField("table_name")
    private String tableName;

    /** 目标字段名 */
    @TableField("field_name")
    private String fieldName;

    /** 操作值/表达式 */
    @TableField("operation_value")
    private String operationValue;

    /** 值类型: CONSTANT-常量, EXPRESSION-表达式, FORM_FIELD-表单字段, VARIABLE-流程变量 */
    @TableField("value_type")
    private String valueType;

    /** 触发时机: START-启动时, END-结束时, TRANSITION-流转时, STEP_ENTER-进入步骤, STEP_EXIT-离开步骤 */
    @TableField("trigger_timing")
    private String triggerTiming;

    /** 条件表达式（满足条件才执行） */
    @TableField("condition_expression")
    private String conditionExpression;

    /** SQL内容（EXECUTE_SQL类型时使用） */
    @TableField("sql_content")
    private String sqlContent;

    /** API端点（CALL_API类型时使用） */
    @TableField("api_endpoint")
    private String apiEndpoint;

    /** API请求方法: GET, POST, PUT, DELETE */
    @TableField("api_method")
    private String apiMethod;

    /** API请求头（JSON格式） */
    @TableField("api_headers")
    private String apiHeaders;

    /** API请求体（JSON格式） */
    @TableField("api_body")
    private String apiBody;

    /** 是否启用 */
    @TableField("is_enabled")
    private Boolean isEnabled;

    /** 执行顺序 */
    @TableField("sort_order")
    private Integer sortOrder;

    /** 扩展配置（JSON格式） */
    @TableField("extra_config")
    private String extraConfig;

    /** 备注 */
    @TableField("remark")
    private String remark;

    /** 创建者 */
    @TableField(value = "create_by", fill = FieldFill.INSERT)
    private Long createBy;

    /** 创建时间 */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(value = "update_by", fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;

    /** 更新时间 */
    @TableField(value = "update_time", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志: 0-未删除, 1-已删除 */
    @TableField("del_flag")
    private Integer delFlag;
}
