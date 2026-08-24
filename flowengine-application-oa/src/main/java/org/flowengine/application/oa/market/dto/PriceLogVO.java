package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 价格变更日志VO
 *
 * @author 陈伟华
 */
public class PriceLogVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private Long logId;

    /** 价格ID */
    private Long priceId;

    /** 产品ID */
    private Long productId;

    /** 操作类型 */
    private Integer operateType;

    /** 操作类型名称 */
    private String operateTypeName;

    /** 操作人ID */
    private Long operateUserId;

    /** 操作人名称 */
    private String operateUserName;

    /** 原价 */
    private BigDecimal originalPrice;

    /** 老价格（对应 PO 的 oldPrice） */
    private BigDecimal oldPrice;

    /** 新价格 */
    private BigDecimal newPrice;

    /** 变更原因 */
    private String changeReason;

    /** 操作时间 */
    private LocalDateTime operateTime;

    /** 操作人 */
    private String operator;

    public PriceLogVO() {}

    public Long getLogId() { return logId; }
    public void setLogId(Long logId) { this.logId = logId; }

    public Long getPriceId() { return priceId; }
    public void setPriceId(Long priceId) { this.priceId = priceId; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public Integer getOperateType() { return operateType; }
    public void setOperateType(Integer operateType) { this.operateType = operateType; }

    public String getOperateTypeName() { return operateTypeName; }
    public void setOperateTypeName(String operateTypeName) { this.operateTypeName = operateTypeName; }

    public Long getOperateUserId() { return operateUserId; }
    public void setOperateUserId(Long operateUserId) { this.operateUserId = operateUserId; }

    public String getOperateUserName() { return operateUserName; }
    public void setOperateUserName(String operateUserName) { this.operateUserName = operateUserName; }

    public BigDecimal getOriginalPrice() { return originalPrice; }
    public void setOriginalPrice(BigDecimal originalPrice) { this.originalPrice = originalPrice; }

    public BigDecimal getNewPrice() { return newPrice; }
    public void setNewPrice(BigDecimal newPrice) { this.newPrice = newPrice; }

    public BigDecimal getOldPrice() { return oldPrice; }
    public void setOldPrice(BigDecimal oldPrice) { this.oldPrice = oldPrice; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public LocalDateTime getOperateTime() { return operateTime; }
    public void setOperateTime(LocalDateTime operateTime) { this.operateTime = operateTime; }

    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PriceLogVO that = (PriceLogVO) o;
        return Objects.equals(logId, that.logId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(logId);
    }

    @Override
    public String toString() {
        return "PriceLogVO{" +
                "logId=" + logId +
                ", priceId=" + priceId +
                ", productId=" + productId +
                ", operateType=" + operateType +
                ", operateUserName='" + operateUserName + '\'' +
                ", operateTime=" + operateTime +
                '}';
    }
}
