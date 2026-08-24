package org.flowengine.workflow.application.step.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 数据操作保存请求DTO
 */
@Data
@Schema(name = "DataOperationSaveRequest", description = "数据操作保存请求")
public class DataOperationSaveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID")
    private String definitionId;

    @Schema(description = "操作列表")
    private List<DataOperationDTO> operations;
}
