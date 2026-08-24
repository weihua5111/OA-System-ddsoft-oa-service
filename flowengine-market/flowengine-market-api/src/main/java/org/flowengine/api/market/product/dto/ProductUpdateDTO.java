package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 产品更新 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "产品更新")
@Data
public class ProductUpdateDTO {

    @Schema(description = "产品ID")
    @NotBlank(message = "产品ID不能为空")
    private String id;

    @Schema(description = "产品编码")
    private String productCode;

    @Schema(description = "产品名称")
    private String productName;

    @Schema(description = "产品描述")
    private String description;

    @Schema(description = "产品图片")
    private String image;

    @Schema(description = "产品图片列表(JSON)")
    private String images;

    @Schema(description = "分类ID")
    private Long categoryId;

    @Schema(description = "产品类型: 1-普通商品, 2-虚拟商品, 3-卡券商品")
    private Integer productType;

    @Schema(description = "原价")
    private BigDecimal originalPrice;

    @Schema(description = "现价")
    private BigDecimal price;

    @Schema(description = "库存")
    private Integer stock;

    @Schema(description = "单位")
    private String unit;

    @Schema(description = "状态: 0-下架, 1-上架")
    private Integer status;

    @Schema(description = "是否推荐: 0-否, 1-是")
    private Integer isRecommend;

    @Schema(description = "标签(JSON数组)")
    private String tags;

    @Schema(description = "规格列表(JSON)")
    private String prices;

    @Schema(description = "封面图")
    private String coverImage;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "备注")
    private String remark;

    // ==================== 兼容 getter ====================

    public String getProductCode() {
        return this.productCode;
    }

    public String getCoverImage() {
        return this.coverImage != null ? this.coverImage : this.image;
    }

    public Integer getSort() {
        return this.sort;
    }

    public String getRemark() {
        return this.remark;
    }

    public String getSpecs() {
        return this.prices;
    }
}