package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 业务配置分类创建DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务配置分类创建DTO")
public class BusinessConfigCategoryCreateDTO {

    @Schema(description = "分类编码")
    @NotBlank(message = "分类编码不能为空")
    private String categoryCode;

    @Schema(description = "分类名称")
    @NotBlank(message = "分类名称不能为空")
    private String categoryName;

    @Schema(description = "父分类ID")
    private Long parentId;

    @Schema(description = "分类图标")
    private String icon;

    @Schema(description = "排序")
    private Integer sort = 0;

    @Schema(description = "状态（0-禁用 1-启用）")
    private Integer status = 1;

    @Schema(description = "备注")
    private String remark;
}
