package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 流程分类列表DTO
 */
@Data
@Schema(description = "流程分类列表")
public class CategoryListDTO {

    @Schema(description = "分类列表")
    private List<ModelCategoryDTO> categories;
}