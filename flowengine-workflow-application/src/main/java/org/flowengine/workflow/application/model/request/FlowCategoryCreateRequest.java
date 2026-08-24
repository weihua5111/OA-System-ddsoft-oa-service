package org.flowengine.workflow.application.model.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 创建流程分类请求
 */
@Data
@Schema(description = "创建流程分类请求")
public class FlowCategoryCreateRequest {

    @NotBlank(message = "分类名称不能为空")
    @Schema(description = "分类名称")
    private String name;

    @Schema(description = "分类编码")
    private String code;

    @Schema(description = "父级ID")
    private String parentId;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "状态: 0-正常 1-停用")
    private Integer status;
}
