package org.flowengine.api.market.product.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 订单统计 DTO
 *
 * @author 陈伟华
 */
@Schema(description = "订单统计")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderStatisticsDTO {

    @Schema(description = "开始日期")
    private String startDate;

    @Schema(description = "结束日期")
    private String endDate;

    @Schema(description = "总订单数")
    private Integer totalOrders;

    @Schema(description = "总金额")
    private BigDecimal totalAmount;

    @Schema(description = "待支付订单数")
    private Integer pendingPaymentOrders;

    @Schema(description = "待支付金额")
    private BigDecimal pendingPaymentAmount;

    @Schema(description = "已支付订单数")
    private Integer paidOrders;

    @Schema(description = "已支付金额")
    private BigDecimal paidAmount;

    @Schema(description = "已完成订单数")
    private Integer completedOrders;

    @Schema(description = "已完成金额")
    private BigDecimal completedAmount;

    @Schema(description = "已取消订单数")
    private Integer cancelledOrders;

    @Schema(description = "已取消金额")
    private BigDecimal cancelledAmount;

    @Schema(description = "已退款订单数")
    private Integer refundedOrders;

    @Schema(description = "已退款金额")
    private BigDecimal refundedAmount;

    @Schema(description = "今日订单数")
    private Integer todayOrders;

    @Schema(description = "今日金额")
    private BigDecimal todayAmount;

    @Schema(description = "转化率(%)")
    private Double conversionRate;

    @Schema(description = "平均订单金额")
    private BigDecimal avgOrderAmount;
}