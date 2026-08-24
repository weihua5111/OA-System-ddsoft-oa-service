package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;

/**
 * 数据操作DTO
 */
@Data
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
}
