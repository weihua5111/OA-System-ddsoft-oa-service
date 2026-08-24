package org.flowengine.api.market.product.dto;

import lombok.Data;
import java.io.Serializable;

/**
 * 订单支付DTO
 */
@Data
public class OrderPayDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private String orderId;
    private Integer payMethod;
    private String payChannel;
}
