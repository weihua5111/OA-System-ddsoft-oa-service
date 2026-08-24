package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 订单支付DTO
 *
 * @author 陈伟华
 */
public class OrderPayDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 订单ID */
    private String orderId;

    /** 支付方式(1-微信 2-支付宝 3-银行卡 4-其他) */
    private Integer payType;

    public OrderPayDTO() {}

    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }

    public Integer getPayType() { return payType; }
    public void setPayType(Integer payType) { this.payType = payType; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        OrderPayDTO that = (OrderPayDTO) o;
        return Objects.equals(orderId, that.orderId) &&
                Objects.equals(payType, that.payType);
    }

    @Override
    public int hashCode() {
        return Objects.hash(orderId, payType);
    }

    @Override
    public String toString() {
        return "OrderPayDTO{" +
                "orderId='" + orderId + '\'' +
                ", payType=" + payType +
                '}';
    }
}
