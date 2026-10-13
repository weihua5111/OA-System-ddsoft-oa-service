package org.flowengine.workflow.domain.model.definition;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 数据操作配置领域模型（对应 fe_wf_data_operation 表）
 * <p>
 * 字段与 {@code DataOperationPO} 逐字同名、顺序一致：一对一无增减，
 * 避免 PO↔领域模型互转时静默漏字段。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataOperation {

    /** 主键 */
    private Long id;

    /** 流程定义ID */
    private String definitionId;

    /** 步骤ID（可选，用于步骤级操作） */
    private String stepId;

    /** 流程实例ID（运行时使用） */
    private String procId;

    /** 操作名称 */
    private String operationName;

    /** 操作类型: UPDATE_FIELD-更新字段, SET_VARIABLE-设置变量, CALL_API-调用API, EXECUTE_SQL-执行SQL */
    private String operationType;

    /** 目标表名 */
    private String tableName;

    /** 目标字段名 */
    private String fieldName;

    /** 操作值/表达式 */
    private String operationValue;

    /** 值类型: CONSTANT-常量, EXPRESSION-表达式, FORM_FIELD-表单字段, VARIABLE-流程变量 */
    private String valueType;

    /** 触发时机: START-启动时, END-结束时, TRANSITION-流转时, STEP_ENTER-进入步骤, STEP_EXIT-离开步骤 */
    private String triggerTiming;

    /** 条件表达式（满足条件才执行） */
    private String conditionExpression;

    /** SQL内容（EXECUTE_SQL类型时使用） */
    private String sqlContent;

    /** API端点（CALL_API类型时使用） */
    private String apiEndpoint;

    /** API请求方法: GET, POST, PUT, DELETE */
    private String apiMethod;

    /** API请求头（JSON格式） */
    private String apiHeaders;

    /** API请求体（JSON格式） */
    private String apiBody;

    /** 是否启用 */
    private Boolean isEnabled;

    /** 执行顺序 */
    private Integer sortOrder;

    /** 扩展配置（JSON格式） */
    private String extraConfig;

    /** 备注 */
    private String remark;

    /** 创建者 */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private Long updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-未删除, 1-已删除 */
    private Integer delFlag;
}