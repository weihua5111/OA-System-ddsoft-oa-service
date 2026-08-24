package org.flowengine.workflow.application.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 模型分类DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(description = "模型分类")
public class ModelCategoryDTO implements Serializable {

    @Schema(description = "分类ID")
    private Long id;

    @Schema(description = "分类名称")
    private String name;

    @Schema(description = "分类编码")
    private String code;

    @Schema(description = "父分类ID")
    private String parentId;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "状态 0-正常, 1-禁用")
    private Integer status;
}
