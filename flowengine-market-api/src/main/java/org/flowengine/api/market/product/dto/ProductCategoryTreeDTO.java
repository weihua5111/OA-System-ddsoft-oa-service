package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 产品分类树 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "产品分类树")
@Data
public class ProductCategoryTreeDTO {

    @Schema(description = "分类ID")
    private String id;

    @Schema(description = "分类编码")
    private String categoryCode;

    @Schema(description = "分类ID")
    private Long categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "父分类ID")
    private String parentId;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "分类图标")
    private String icon;

    @Schema(description = "分类图片")
    private String image;

    @Schema(description = "分类描述")
    private String description;

    @Schema(description = "状态: 0-禁用, 1-启用")
    private Integer status;

    @Schema(description = "层级路径")
    private String path;

    @Schema(description = "子分类列表")
    private List<ProductCategoryTreeDTO> children;

    @Schema(description = "产品数量")
    private Integer productCount;

    @Schema(description = "是否展开")
    private Boolean expand;

    @Schema(description = "是否有子节点")
    private Boolean hasChildren;
}