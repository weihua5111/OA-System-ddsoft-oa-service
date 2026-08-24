package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * 产品详情 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "产品详情")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductDTO {

    @Schema(description = "产品ID")
    private String id;

    @Schema(description = "产品编码")
    private String productCode;

    @Schema(description = "产品名称")
    private String productName;

    @Schema(description = "产品描述")
    private String description;

    @Schema(description = "产品图片")
    private String image;

    @Schema(description = "封面图")
    private String coverImage;

    @Schema(description = "产品图片列表")
    private List<String> images;

    @Schema(description = "分类ID")
    private Long categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "产品类型: 1-普通商品, 2-虚拟商品, 3-卡券商品")
    private Integer productType;

    @Schema(description = "原价")
    private BigDecimal originalPrice;

    @Schema(description = "现价")
    private BigDecimal price;

    @Schema(description = "库存")
    private Integer stock;

    @Schema(description = "销量")
    private Integer sales;

    @Schema(description = "浏览量")
    private Integer viewCount;

    @Schema(description = "销量")
    private Integer salesCount;

    @Schema(description = "单位")
    private String unit;

    @Schema(description = "状态: 0-下架, 1-上架")
    private Integer status;

    @Schema(description = "是否推荐: 0-否, 1-是")
    private Integer isRecommend;

    @Schema(description = "标签")
    private List<String> tags;

    @Schema(description = "规格列表")
    private List<ProductPriceDTO> prices;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建人")
    private String createBy;

    @Schema(description = "创建时间")
    private String createTime;

    @Schema(description = "更新人")
    private String updateBy;

    @Schema(description = "更新时间")
    private String updateTime;
}