package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 价格创建 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "价格创建")
@Data
public class PriceCreateDTO {

    @Schema(description = "产品ID")
    @NotNull(message = "产品ID不能为空")
    private Long productId;

    @Schema(description = "规格名称")
    @NotBlank(message = "规格名称不能为空")
    private String priceName;

    @Schema(description = "规格值(JSON)")
    private String specifications;

    @Schema(description = "价格")
    @NotNull(message = "价格不能为空")
    private BigDecimal price;

    @Schema(description = "划线价")
    private BigDecimal originalPrice;

    @Schema(description = "库存")
    private Integer stock = 0;

    @Schema(description = "成本价")
    private BigDecimal costPrice;

    @Schema(description = "重量(kg)")
    private BigDecimal weight;

    @Schema(description = "是否启用")
    private Integer status = 1;

    @Schema(description = "排序")
    private Integer sort = 0;

    @Schema(description = "开始时间")
    private String startTime;

    @Schema(description = "结束时间")
    private String endTime;
}