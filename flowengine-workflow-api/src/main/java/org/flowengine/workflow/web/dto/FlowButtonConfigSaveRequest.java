package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;

/**
 * 按钮配置保存请求
 */
@Data
@Schema(name = "FlowButtonConfigSaveRequest", description = "按钮配置保存请求")
public class FlowButtonConfigSaveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID", required = true)
    private String definitionId;

    @Schema(description = "按钮配置JSON", required = true)
    private String config;
}
