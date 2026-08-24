package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

@Schema(name = "FlowButtonConfigSaveRequest", description = "流程按钮配置保存请求")
public class FlowButtonConfigSaveRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "配置对象")
    private FlowButtonConfigDTO config;

    public String getDefinitionId() { return definitionId; }
    public void setDefinitionId(String definitionId) { this.definitionId = definitionId; }
    public FlowButtonConfigDTO getConfig() { return config; }
    public void setConfig(FlowButtonConfigDTO config) { this.config = config; }
}
