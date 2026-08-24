package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 产品价格 DTO（规格）
 *
 * @author 陈伟华
 */
@Schema(description = "产品价格规格")
@Data
@Builder
public class ProductPriceDTO {

    @Schema(description = "价格ID")
    private String priceId;

    @Schema(description = "规格名称")
    private String priceName;

    @Schema(description = "规格值(JSON)")
    private String specifications;

    @Schema(description = "价格")
    private BigDecimal price;

    @Schema(description = "库存")
    private Integer stock;

    @Schema(description = "销量")
    private Integer sales;

    @Schema(description = "是否启用: 0-禁用, 1-启用")
    private Integer status;

    @Schema(description = "排序")
    private Integer sort;
}