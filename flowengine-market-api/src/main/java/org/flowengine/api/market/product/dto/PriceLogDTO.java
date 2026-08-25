package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 价格变更日志 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "价格变更日志")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PriceLogDTO {

    @Schema(description = "日志ID")
    private Long id;

    @Schema(description = "价格ID")
    private Long priceId;

    @Schema(description = "产品ID")
    private Long productId;

    @Schema(description = "产品名称")
    private String productName;

    @Schema(description = "规格名称")
    private String priceName;

    @Schema(description = "原价格")
    private BigDecimal oldPrice;

    @Schema(description = "新价格")
    private BigDecimal newPrice;

    @Schema(description = "变更类型: 1-调价, 2-批量调价, 3-系统调整")
    private Integer changeType;

    @Schema(description = "变更原因")
    private String reason;

    @Schema(description = "操作人")
    private String operator;

    @Schema(description = "创建时间")
    private String createTime;
}