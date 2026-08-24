package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 订单退款DTO
 *
 * @author 陈伟华
 */
public class OrderRefundDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 订单ID */
    private String orderId;

    /** 退款原因 */
    private String refundReason;

    public OrderRefundDTO() {}

    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }

    public String getRefundReason() { return refundReason; }
    public void setRefundReason(String refundReason) { this.refundReason = refundReason; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        OrderRefundDTO that = (OrderRefundDTO) o;
        return Objects.equals(orderId, that.orderId) &&
                Objects.equals(refundReason, that.refundReason);
    }

    @Override
    public int hashCode() {
        return Objects.hash(orderId, refundReason);
    }

    @Override
    public String toString() {
        return "OrderRefundDTO{" +
                "orderId='" + orderId + '\'' +
                ", refundReason='" + refundReason + '\'' +
                '}';
    }
}
