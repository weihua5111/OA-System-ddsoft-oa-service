package org.flowengine.workflow.application.model.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 创建流程模型请求
 */
@Data
@Schema(description = "创建流程模型请求")
public class FlowModelCreateRequest {

    @NotBlank(message = "模型名称不能为空")
    @Schema(description = "模型名称")
    private String name;

    @NotBlank(message = "模型KEY不能为空")
    @Schema(description = "模型KEY")
    private String key;

    @Schema(description = "模型描述")
    private String description;

    @Schema(description = "分类ID")
    private Long categoryId;
}
