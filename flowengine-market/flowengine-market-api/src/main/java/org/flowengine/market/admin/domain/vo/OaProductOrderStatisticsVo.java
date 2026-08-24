package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 订单统计 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaProductOrderStatisticsVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 总订单数 */
    private Long totalOrders;

    /** 待支付订单数 */
    private Long pendingPayment;

    /** 已支付订单数 */
    private Long paid;

    /** 已完成订单数 */
    private Long completed;

    /** 已退款订单数 */
    private Long refunded;

    /** 订单总金额 */
    private BigDecimal totalAmount;

    /** 已支付金额 */
    private BigDecimal paidAmount;

    /** 退款金额 */
    private BigDecimal refundAmount;
}
