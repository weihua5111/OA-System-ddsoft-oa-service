package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 分类数据DTO
 * 用于饼图展示
 *
 */
@Data
@Schema(description = "分类数据DTO")
public class CategoryDTO {

    @Schema(description = "分类名称")
    private String name;

    @Schema(description = "分类值")
    private Integer value;
}
