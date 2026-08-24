package org.flowengine.admin.application.market.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 订单支付DTO
 *
 * @author ChenWeihua
 */
@Data
public class OrderPayDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @NotNull(message = "支付方式不能为空")
    private String payMethod;

    private BigDecimal payAmount;

    private String transactionId;
}