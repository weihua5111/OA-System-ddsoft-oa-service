package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

@Schema(name = "DataOperationDTO", description = "数据操作DTO")
public class DataOperationDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @Schema(description = "操作ID")
    private Long id;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "步骤ID")
    private String stepId;

    @Schema(description = "操作名称")
    private String operationName;

    @Schema(description = "操作类型: UPDATE_FIELD-更新字段, SET_VARIABLE-设置变量, CALL_API-调用API, EXECUTE_SQL-执行SQL")
    private String operationType;

    @Schema(description = "目标表名")
    private String tableName;

    @Schema(description = "目标字段名")
    private String fieldName;

    @Schema(description = "操作值/表达式")
    private String operationValue;

    @Schema(description = "值类型: CONSTANT-常量, EXPRESSION-表达式, FORM_FIELD-表单字段, VARIABLE-流程变量")
    private String valueType;

    @Schema(description = "触发时机: START-启动时, END-结束时, TRANSITION-流转时, STEP_ENTER-进入步骤, STEP_EXIT-离开步骤")
    private String triggerTiming;

    @Schema(description = "条件表达式")
    private String conditionExpression;

    @Schema(description = "SQL内容")
    private String sqlContent;

    @Schema(description = "API端点")
    private String apiEndpoint;

    @Schema(description = "API请求方法")
    private String apiMethod;

    @Schema(description = "是否启用")
    private Boolean isEnabled;

    @Schema(description = "执行顺序")
    private Integer sortOrder;

    @Schema(description = "扩展配置")
    private String extraConfig;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新时间")
    private String updateTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getDefinitionId() { return definitionId; }
    public void setDefinitionId(String definitionId) { this.definitionId = definitionId; }
    public String getStepId() { return stepId; }
    public void setStepId(String stepId) { this.stepId = stepId; }
    public String getOperationName() { return operationName; }
    public void setOperationName(String operationName) { this.operationName = operationName; }
    public String getOperationType() { return operationType; }
    public void setOperationType(String operationType) { this.operationType = operationType; }
    public String getTableName() { return tableName; }
    public void setTableName(String tableName) { this.tableName = tableName; }
    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }
    public String getOperationValue() { return operationValue; }
    public void setOperationValue(String operationValue) { this.operationValue = operationValue; }
    public String getValueType() { return valueType; }
    public void setValueType(String valueType) { this.valueType = valueType; }
    public String getTriggerTiming() { return triggerTiming; }
    public void setTriggerTiming(String triggerTiming) { this.triggerTiming = triggerTiming; }
    public String getConditionExpression() { return conditionExpression; }
    public void setConditionExpression(String conditionExpression) { this.conditionExpression = conditionExpression; }
    public String getSqlContent() { return sqlContent; }
    public void setSqlContent(String sqlContent) { this.sqlContent = sqlContent; }
    public String getApiEndpoint() { return apiEndpoint; }
    public void setApiEndpoint(String apiEndpoint) { this.apiEndpoint = apiEndpoint; }
    public String getApiMethod() { return apiMethod; }
    public void setApiMethod(String apiMethod) { this.apiMethod = apiMethod; }
    public Boolean getIsEnabled() { return isEnabled; }
    public void setIsEnabled(Boolean isEnabled) { this.isEnabled = isEnabled; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getExtraConfig() { return extraConfig; }
    public void setExtraConfig(String extraConfig) { this.extraConfig = extraConfig; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreateTime() { return createTime; }
    public void setCreateTime(String createTime) { this.createTime = createTime; }
    public String getUpdateTime() { return updateTime; }
    public void setUpdateTime(String updateTime) { this.updateTime = updateTime; }
}
