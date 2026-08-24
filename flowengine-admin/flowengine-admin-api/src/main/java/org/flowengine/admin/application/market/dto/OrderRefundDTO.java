package org.flowengine.admin.application.market.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 订单退款DTO
 *
 * @author ChenWeihua
 */
@Data
public class OrderRefundDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private BigDecimal refundAmount;

    private String refundReason;
}