package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * 订单统计VO
 *
 * @author 陈伟华
 */
public class OrderStatisticsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 订单总数 */
    private Long totalCount;

    /** 待支付订单数 */
    private Long waitPayCount;

    /** 已支付订单数 */
    private Long paidCount;

    /** 已核销订单数 */
    private Long writeoffCount;

    /** 已取消订单数 */
    private Long cancelledCount;

    /** 已退款订单数 */
    private Long refundedCount;

    /** 订单总金额 */
    private BigDecimal totalAmount;

    /** 已支付金额 */
    private BigDecimal paidAmount;

    /** 退款金额 */
    private BigDecimal refundAmount;

    public OrderStatisticsVO() {}

    public Long getTotalCount() { return totalCount; }
    public void setTotalCount(Long totalCount) { this.totalCount = totalCount; }

    public Long getWaitPayCount() { return waitPayCount; }
    public void setWaitPayCount(Long waitPayCount) { this.waitPayCount = waitPayCount; }

    public Long getPaidCount() { return paidCount; }
    public void setPaidCount(Long paidCount) { this.paidCount = paidCount; }

    public Long getWriteoffCount() { return writeoffCount; }
    public void setWriteoffCount(Long writeoffCount) { this.writeoffCount = writeoffCount; }

    public Long getCancelledCount() { return cancelledCount; }
    public void setCancelledCount(Long cancelledCount) { this.cancelledCount = cancelledCount; }

    public Long getRefundedCount() { return refundedCount; }
    public void setRefundedCount(Long refundedCount) { this.refundedCount = refundedCount; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }

    public BigDecimal getRefundAmount() { return refundAmount; }
    public void setRefundAmount(BigDecimal refundAmount) { this.refundAmount = refundAmount; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        OrderStatisticsVO that = (OrderStatisticsVO) o;
        return Objects.equals(totalCount, that.totalCount) &&
                Objects.equals(waitPayCount, that.waitPayCount) &&
                Objects.equals(paidCount, that.paidCount) &&
                Objects.equals(writeoffCount, that.writeoffCount) &&
                Objects.equals(cancelledCount, that.cancelledCount) &&
                Objects.equals(refundedCount, that.refundedCount) &&
                Objects.equals(totalAmount, that.totalAmount) &&
                Objects.equals(paidAmount, that.paidAmount) &&
                Objects.equals(refundAmount, that.refundAmount);
    }

    @Override
    public int hashCode() {
        return Objects.hash(totalCount, waitPayCount, paidCount, writeoffCount,
                cancelledCount, refundedCount, totalAmount, paidAmount, refundAmount);
    }

    @Override
    public String toString() {
        return "OrderStatisticsVO{" +
                "totalCount=" + totalCount +
                ", waitPayCount=" + waitPayCount +
                ", paidCount=" + paidCount +
                ", writeoffCount=" + writeoffCount +
                ", cancelledCount=" + cancelledCount +
                ", refundedCount=" + refundedCount +
                ", totalAmount=" + totalAmount +
                ", paidAmount=" + paidAmount +
                ", refundAmount=" + refundAmount +
                '}';
    }
}
