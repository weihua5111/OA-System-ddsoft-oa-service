package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.io.Serializable;

/**
 * 条件配置项DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "ConditionConfigItemDTO", description = "条件配置项DTO")
public class ConditionConfigItemDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @Schema(description = "步骤ID")
    private String stepId;
    
    @Schema(description = "表单ID")
    private String formId;
    
    @Schema(description = "字段ID")
    private String formFieldId;
    
    @Schema(description = "运算符")
    private String operator;
    
    @Schema(description = "值类型")
    private String valType;
    
    @Schema(description = "值")
    private String value;
}