package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 流程模型分类DTO
 */
@Data
@Schema(description = "流程模型分类")
public class ModelCategoryDTO {

    @Schema(description = "分类ID")
    private Long id;

    @Schema(description = "分类名称")
    private String name;

    @Schema(description = "分类编码")
    private String code;

    @Schema(description = "父级ID")
    private String parentId;

    @Schema(description = "排序号")
    private Integer sort;

    @Schema(description = "状态: 0-正常 1-停用")
    private Integer status;
}
