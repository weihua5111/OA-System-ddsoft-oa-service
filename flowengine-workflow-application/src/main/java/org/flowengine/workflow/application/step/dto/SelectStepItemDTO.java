package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.io.Serializable;

/**
 * 选人步骤项DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "SelectStepItemDTO", description = "选人步骤项DTO")
public class SelectStepItemDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @Schema(description = "步骤ID")
    private String stepId;
    
    @Schema(description = "表单ID")
    private String formId;
    
    @Schema(description = "字段ID")
    private String formFieldId;
}