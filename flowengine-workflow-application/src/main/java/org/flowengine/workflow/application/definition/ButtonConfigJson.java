package org.flowengine.workflow.application.definition;

import java.io.Serializable;
import java.util.List;

/**
 * 按钮配置JSON结构
 * 用于解析存储在数据库中的按钮配置JSON
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public class ButtonConfigJson implements Serializable {
    private static final long serialVersionUID = 1L;

    private Boolean startFlowAppButton;
    private Boolean hideInTodo;
    private List<NormalButtonJson> normalButtons;
    private List<CustomButtonJson> customButtons;
    private String headPosition;
    private String upAndDownSpacing;
    private String originalAngle;

    public Boolean getStartFlowAppButton() { return startFlowAppButton; }
    public void setStartFlowAppButton(Boolean startFlowAppButton) { this.startFlowAppButton = startFlowAppButton; }
    public Boolean getHideInTodo() { return hideInTodo; }
    public void setHideInTodo(Boolean hideInTodo) { this.hideInTodo = hideInTodo; }
    public List<NormalButtonJson> getNormalButtons() { return normalButtons; }
    public void setNormalButtons(List<NormalButtonJson> normalButtons) { this.normalButtons = normalButtons; }
    public List<CustomButtonJson> getCustomButtons() { return customButtons; }
    public void setCustomButtons(List<CustomButtonJson> customButtons) { this.customButtons = customButtons; }
    public String getHeadPosition() { return headPosition; }
    public void setHeadPosition(String headPosition) { this.headPosition = headPosition; }
    public String getUpAndDownSpacing() { return upAndDownSpacing; }
    public void setUpAndDownSpacing(String upAndDownSpacing) { this.upAndDownSpacing = upAndDownSpacing; }
    public String getOriginalAngle() { return originalAngle; }
    public void setOriginalAngle(String originalAngle) { this.originalAngle = originalAngle; }
}

/**
 * 常规按钮JSON结构
 */
class NormalButtonJson implements Serializable {
    private static final long serialVersionUID = 1L;

    private String key;
    private Boolean value;
    private String label;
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

/**
 * 自定义按钮JSON结构
 */
class CustomButtonJson implements Serializable {
    private static final long serialVersionUID = 1L;

    private String key;
    private String label;
    private String type;
    private String color;
    private String icon;
    private String permission;
    private Boolean enabled;
    private String clickEvent;
    private String confirmText;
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
