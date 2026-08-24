package org.flowengine.workflow.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;

/**
 * 数据操作保存请求
 */
@Data
@Schema(name = "DataOperationSaveRequest", description = "数据操作保存请求")
public class DataOperationSaveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义ID", required = true)
    private String definitionId;

    @Schema(description = "数据操作配置JSON", required = true)
    private String operations;
}
