package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

/**
 * 自定义按钮DTO
 */
@Schema(name = "CustomButtonDTO", description = "自定义按钮DTO")
public class CustomButtonDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @Schema(description = "按钮key")
    private String key;
    
    @Schema(description = "按钮文案")
    private String label;
    
    @Schema(description = "按钮类型")
    private String type;
    
    @Schema(description = "按钮颜色")
    private String color;
    
    @Schema(description = "图标")
    private String icon;
    
    @Schema(description = "权限标识")
    private String permission;
    
    @Schema(description = "是否启用")
    private Boolean enabled;
    
    @Schema(description = "点击事件")
    private String clickEvent;
    
    @Schema(description = "确认文案")
    private String confirmText;
    
    @Schema(description = "排序")
    private Integer sort;

    public String getKey() { return key; }
    public void setKey(String key) { this.key = key; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }
    public String getPermission() { return permission; }
    public void setPermission(String permission) { this.permission = permission; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public String getClickEvent() { return clickEvent; }
    public void setClickEvent(String clickEvent) { this.clickEvent = clickEvent; }
    public String getConfirmText() { return confirmText; }
    public void setConfirmText(String confirmText) { this.confirmText = confirmText; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
}
