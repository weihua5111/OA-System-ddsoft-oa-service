package org.flowengine.workflow.application.model.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 模型更新请求
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(description = "模型更新请求")
public class ModelUpdateRequest {

    @Schema(description = "模型名称")
    private String name;

    @Schema(description = "模型描述")
    private String description;

    @Schema(description = "分类ID")
    private String categoryId;

    @Schema(description = "模型编辑器JSON")
    private String modelEditorJson;

    @Schema(description = "表单JSON")
    private String formJson;
}
