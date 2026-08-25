package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 价格/规格 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "价格/规格")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PriceDTO {

    @Schema(description = "价格ID")
    private Long priceId;

    @Schema(description = "价格编号")
    private String priceCode;

    @Schema(description = "产品ID")
    private Long productId;

    @Schema(description = "产品名称")
    private String productName;

    @Schema(description = "规格名称")
    private String priceName;

    @Schema(description = "规格值(JSON)")
    private String specifications;

    @Schema(description = "价格类型")
    private Integer priceType;

    @Schema(description = "价格")
    private BigDecimal price;

    @Schema(description = "划线价")
    private BigDecimal originalPrice;

    @Schema(description = "折扣")
    private Double discount;

    @Schema(description = "库存")
    private Integer minQuantity;

    @Schema(description = "销量")
    private Integer maxQuantity;

    @Schema(description = "成本价")
    private BigDecimal costPrice;

    @Schema(description = "重量(kg)")
    private BigDecimal weight;

    @Schema(description = "是否启用")
    private Integer status;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "开始时间")
    private String startTime;

    @Schema(description = "结束时间")
    private String endTime;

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