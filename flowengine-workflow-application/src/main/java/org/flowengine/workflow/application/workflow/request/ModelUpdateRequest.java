package org.flowengine.workflow.application.workflow.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 更新流程模型请求
 */
@Data
@Schema(description = "更新流程模型请求")
public class ModelUpdateRequest {

    @Schema(description = "模型名称")
    private String name;

    @Schema(description = "模型描述")
    private String description;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "模型JSON")
    private String modelEditorJson;

    @Schema(description = "表单JSON")
    private String formJson;

    @Schema(description = "表单类型")
    private String formType;
}
