package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.io.Serializable;

/**
 * 看板配置DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "KanbanConfigDTO", description = "看板配置DTO")
public class KanbanConfigDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @Schema(description = "是否启用")
    private Boolean enabled;
    
    @Schema(description = "步骤样式")
    private String stepStyle;
    
    @Schema(description = "不显示原tab")
    private Boolean hideOriginalTab;
}