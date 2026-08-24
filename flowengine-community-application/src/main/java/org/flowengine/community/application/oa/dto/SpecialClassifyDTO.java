package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 专题分类创建/编辑 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Schema(description = "专题分类创建/编辑DTO")
public record SpecialClassifyDTO(
        @Schema(description = "分类ID（编辑时必填）")
        Long id,

        @Schema(description = "分类名称", required = true)
        String classifyName,

        @Schema(description = "父级ID")
        String parentId,

        @Schema(description = "栏目ID")
        String classifyId,

        @Schema(description = "排序号")
        Integer sort,

        @Schema(description = "状态: 0-禁用 1-启用")
        String status,

        @Schema(description = "创建者")
        String createBy,

        @Schema(description = "更新者")
        String updateBy
) {
}
