package org.flowengine.workflow.application.definition.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 编号配置保存请求
 */
@Data
@Schema(name = "SerialNumberSaveRequest", description = "编号配置保存请求")
public class SerialNumberSaveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID", required = true)
    private String definitionId;

    @Schema(description = "编号配置JSON", required = true)
    private String config;
}
