package org.flowengine.workflow.application.model.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 更新流程模型请求
 */
@Data
@Schema(description = "更新流程模型请求")
public class FlowModelUpdateRequest {

    @Schema(description = "模型名称")
    private String name;

    @Schema(description = "模型描述")
    private String description;

    @Schema(description = "分类ID")
    private Long categoryId;

    @Schema(description = "模型编辑器JSON")
    private String modelEditorJson;

    @Schema(description = "表单JSON")
    private String formJson;
}
