package org.flowengine.community.application.oa.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 服务分类创建 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "服务分类创建DTO")
public class ServiceCategoryCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank(message = "分类名称不能为空")
    @Schema(description = "分类名称")
    private String name;

    @Schema(description = "分类描述")
    private String description;

    @Schema(description = "分类编码")
    private String code;

    @Schema(description = "分类层级")
    private String level;

    @Schema(description = "父分类ID")
    private String parentId;

    @Schema(description = "排序号")
    private Integer sort;

    @Schema(description = "图标")
    private String icon;

    @Schema(description = "颜色")
    private String color;

    @Schema(description = "备注")
    private String memo;

    @Schema(description = "状态")
    private Integer status;
}
