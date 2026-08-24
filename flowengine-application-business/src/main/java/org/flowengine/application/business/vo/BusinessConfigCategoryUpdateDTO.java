package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 业务配置分类更新DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务配置分类更新DTO")
public class BusinessConfigCategoryUpdateDTO {

    @Schema(description = "分类ID")
    @NotNull(message = "分类ID不能为空")
    private Long id;

    @Schema(description = "分类编码")
    private String categoryCode;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "父分类ID")
    private Long parentId;

    @Schema(description = "分类图标")
    private String icon;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "状态（0-禁用 1-启用）")
    private Integer status;

    @Schema(description = "备注")
    private String remark;
}
