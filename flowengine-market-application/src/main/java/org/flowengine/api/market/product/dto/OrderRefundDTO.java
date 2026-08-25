package org.flowengine.api.market.product.dto;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 订单退款DTO
 */
@Data
public class OrderRefundDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private String orderId;
    private BigDecimal refundAmount;
    private String refundReason;
    private Integer refundType;
}
