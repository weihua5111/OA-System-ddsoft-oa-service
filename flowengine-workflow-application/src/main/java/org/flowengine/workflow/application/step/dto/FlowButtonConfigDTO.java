package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;
import java.util.List;

@Schema(name = "FlowButtonConfigDTO", description = "流程按钮配置DTO")
public class FlowButtonConfigDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @Schema(description = "按钮配置ID")
    private Long id;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "配置JSON")
    private String config;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新时间")
    private String updateTime;

    @Schema(description = "是否启用流程应用按钮")
    private Boolean startFlowAppButton;

    @Schema(description = "是否在待办中隐藏")
    private Boolean hideInTodo;

    @Schema(description = "常规按钮列表")
    private List<NormalButtonDTO> normalButtons;

    @Schema(description = "自定义按钮列表")
    private List<CustomButtonDTO> customButtons;

    @Schema(description = "头部位置")
    private String headPosition;

    @Schema(description = "上下间距")
    private String upAndDownSpacing;

    @Schema(description = "圆角度")
    private String originalAngle;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getDefinitionId() { return definitionId; }
    public void setDefinitionId(String definitionId) { this.definitionId = definitionId; }
    public String getConfig() { return config; }
    public void setConfig(String config) { this.config = config; }
    public String getCreateTime() { return createTime; }
    public void setCreateTime(String createTime) { this.createTime = createTime; }
    public String getUpdateTime() { return updateTime; }
    public void setUpdateTime(String updateTime) { this.updateTime = updateTime; }
    public Boolean getStartFlowAppButton() { return startFlowAppButton; }
    public void setStartFlowAppButton(Boolean startFlowAppButton) { this.startFlowAppButton = startFlowAppButton; }
    public Boolean getHideInTodo() { return hideInTodo; }
    public void setHideInTodo(Boolean hideInTodo) { this.hideInTodo = hideInTodo; }
    public List<NormalButtonDTO> getNormalButtons() { return normalButtons; }
    public void setNormalButtons(List<NormalButtonDTO> normalButtons) { this.normalButtons = normalButtons; }
    public List<CustomButtonDTO> getCustomButtons() { return customButtons; }
    public void setCustomButtons(List<CustomButtonDTO> customButtons) { this.customButtons = customButtons; }
    public String getHeadPosition() { return headPosition; }
    public void setHeadPosition(String headPosition) { this.headPosition = headPosition; }
    public String getUpAndDownSpacing() { return upAndDownSpacing; }
    public void setUpAndDownSpacing(String upAndDownSpacing) { this.upAndDownSpacing = upAndDownSpacing; }
    public String getOriginalAngle() { return originalAngle; }
    public void setOriginalAngle(String originalAngle) { this.originalAngle = originalAngle; }
}
