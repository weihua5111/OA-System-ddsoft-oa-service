package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 价格更新 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "价格更新")
@Data
public class PriceUpdateDTO {

    @Schema(description = "价格ID")
    @NotBlank(message = "价格ID不能为空")
    private String id;

    @Schema(description = "产品ID")
    private String productId;

    @Schema(description = "规格名称")
    private String priceName;

    @Schema(description = "规格值(JSON)")
    private String specifications;

    @Schema(description = "价格")
    private BigDecimal price;

    @Schema(description = "划线价")
    private BigDecimal originalPrice;

    @Schema(description = "库存")
    private Integer stock;

    @Schema(description = "成本价")
    private BigDecimal costPrice;

    @Schema(description = "重量(kg)")
    private BigDecimal weight;

    @Schema(description = "开始时间")
    private String startTime;

    @Schema(description = "结束时间")
    private String endTime;

    @Schema(description = "是否启用")
    private Integer status;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "备注")
    private String remark;

    // ==================== 兼容 getter ====================

    public String getProductId() {
        return this.productId;
    }

    public String getStartTime() {
        return this.startTime;
    }

    public String getEndTime() {
        return this.endTime;
    }
}