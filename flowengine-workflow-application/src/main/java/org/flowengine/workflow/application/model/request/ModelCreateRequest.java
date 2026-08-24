package org.flowengine.workflow.application.model.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 模型创建请求
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(description = "模型创建请求")
public class ModelCreateRequest {

    @NotBlank(message = "模型名称不能为空")
    @Schema(description = "模型名称")
    private String name;

    @NotBlank(message = "模型Key不能为空")
    @Schema(description = "模型Key")
    private String key;

    @Schema(description = "模型描述")
    private String description;

    @Schema(description = "分类ID")
    private String categoryId;
}
