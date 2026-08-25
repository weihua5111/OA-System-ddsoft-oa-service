package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 产品查询 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "产品查询条件")
@Data
public class ProductQueryDTO {

    @Schema(description = "页码")
    @Min(value = 1, message = "页码最小为1")
    private Integer pageNum = 1;

    @Schema(description = "每页数量")
    @Min(value = 1, message = "每页数量最小为1")
    @Max(value = 100, message = "每页数量最大为100")
    private Integer pageSize = 10;

    @Schema(description = "产品名称")
    private String productName;

    @Schema(description = "分类ID")
    private Long categoryId;

    @Schema(description = "产品状态: 0-下架, 1-上架")
    private Integer status;

    @Schema(description = "产品类型: 1-普通商品, 2-虚拟商品, 3-卡券商品")
    private Integer productType;

    @Schema(description = "是否推荐: 0-否, 1-是")
    private Integer isRecommend;

    @Schema(description = "关键词")
    private String keyword;
}