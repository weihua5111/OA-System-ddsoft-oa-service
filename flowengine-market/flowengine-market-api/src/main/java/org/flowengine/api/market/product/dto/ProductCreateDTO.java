package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 产品创建 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "产品创建")
@Data
public class ProductCreateDTO {

    @Schema(description = "产品编码")
    private String productCode;

    @Schema(description = "产品名称")
    @NotBlank(message = "产品名称不能为空")
    private String productName;

    @Schema(description = "产品描述")
    private String description;

    @Schema(description = "产品图片")
    private String image;

    @Schema(description = "产品图片列表(JSON)")
    private String images;

    @Schema(description = "分类ID")
    @NotNull(message = "分类ID不能为空")
    private Long categoryId;

    @Schema(description = "产品类型: 1-普通商品, 2-虚拟商品, 3-卡券商品")
    private Integer productType;

    @Schema(description = "原价")
    private BigDecimal originalPrice;

    @Schema(description = "现价")
    @NotNull(message = "现价不能为空")
    private BigDecimal price;

    @Schema(description = "库存")
    private Integer stock = 0;

    @Schema(description = "单位")
    private String unit;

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

    public String getSpecs() {
        return this.prices;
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
}