package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 专题栏目创建/编辑 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Schema(description = "专题栏目创建/编辑DTO")
public record SpecialColumnDTO(
        @Schema(description = "栏目ID（编辑时必填）")
        Long id,

        @Schema(description = "栏目名称", required = true)
        String columnName,

        @Schema(description = "栏目编码", required = true)
        String columnCode,

        @Schema(description = "分类ID")
        String classifyId,

        @Schema(description = "封面URL")
        String coverUrl,

        @Schema(description = "栏目描述")
        String description,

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
