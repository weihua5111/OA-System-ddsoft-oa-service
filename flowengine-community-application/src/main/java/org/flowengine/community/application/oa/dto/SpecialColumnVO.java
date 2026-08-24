package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 专题栏目 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Schema(description = "专题栏目视图对象")
public record SpecialColumnVO(
        @Schema(description = "栏目ID")
        Long id,

        @Schema(description = "栏目名称")
        String columnName,

        @Schema(description = "栏目编码")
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

        @Schema(description = "创建时间")
        String createTime,

        @Schema(description = "更新者")
        String updateBy,

        @Schema(description = "更新时间")
        String updateTime
) {
}
