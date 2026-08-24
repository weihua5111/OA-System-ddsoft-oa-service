package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 产品分类 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "产品分类")
@Data
public class ProductCategoryDTO {

    @Schema(description = "分类ID")
    private String id;

    @Schema(description = "分类编码")
    private String categoryCode;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "父分类ID")
    private String parentId;

    @Schema(description = "层级")
    private Integer level;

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

    @Schema(description = "子分类")
    private List<ProductCategoryDTO> children;

    @Schema(description = "产品数量")
    private Integer productCount;

    @Schema(description = "创建人")
    private String createBy;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新人")
    private String updateBy;

    @Schema(description = "更新时间")
    private String updateTime;
}