package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

/**
 * 常规按钮DTO
 */
@Schema(name = "NormalButtonDTO", description = "常规按钮DTO")
public class NormalButtonDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @Schema(description = "按钮key")
    private String key;
    
    @Schema(description = "是否启用")
    private Boolean value;
    
    @Schema(description = "按钮文案")
    private String label;
    
    @Schema(description = "按钮类型")
    private String type;

    public String getKey() { return key; }
    public void setKey(String key) { this.key = key; }
    public Boolean getValue() { return value; }
    public void setValue(Boolean value) { this.value = value; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
}
