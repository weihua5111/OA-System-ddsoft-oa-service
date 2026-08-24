package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.io.Serializable;

/**
 * 按钮配置项DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "ButtonConfigItemDTO", description = "按钮配置项DTO")
public class ButtonConfigItemDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @Schema(description = "是否显示")
    private Boolean detailShow;
    
    @Schema(description = "按钮文案")
    private String button;
    
    @Schema(description = "事件类型")
    private String event;
    
    @Schema(description = "启动业务值")
    private String value;
    
    @Schema(description = "启动业务名称")
    private String flowName;
}