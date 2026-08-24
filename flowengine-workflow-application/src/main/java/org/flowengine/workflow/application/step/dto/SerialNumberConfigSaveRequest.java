package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 编号配置保存请求DTO
 */
@Data
@Schema(name = "SerialNumberConfigSaveRequest", description = "编号配置保存请求")
public class SerialNumberConfigSaveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "配置对象")
    private SerialNumberConfigDTO config;
}
