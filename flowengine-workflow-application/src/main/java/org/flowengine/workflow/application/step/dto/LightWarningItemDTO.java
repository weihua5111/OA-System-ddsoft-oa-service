package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.io.Serializable;

/**
 * 亮灯预警项DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "LightWarningItemDTO", description = "亮灯预警项DTO")
public class LightWarningItemDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @Schema(description = "比较类型")
    private String compareType;
    
    @Schema(description = "数据来源")
    private String dataSource;
    
    @Schema(description = "流程ID")
    private String process;
    
    @Schema(description = "步骤ID")
    private String stepId;
    
    @Schema(description = "表单ID")
    private String formId;
    
    @Schema(description = "字段ID")
    private String formFieldId;
    
    @Schema(description = "统计类型")
    private String statisticsType;
    
    @Schema(description = "比较值")
    private String compareValue;
}