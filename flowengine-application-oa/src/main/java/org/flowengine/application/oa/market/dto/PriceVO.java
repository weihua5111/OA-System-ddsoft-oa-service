package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 价格VO
 *
 * @author 陈伟华
 */
public class PriceVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private Long priceId;

    /** 价格编码 */
    private String priceCode;

    /** 价格名称 */
    private String priceName;

    /** 产品ID */
    private Long productId;

    /** 产品名称 */
    private String productName;

    /** 规格ID */
    private Long specId;

    /** 规格名称 */
    private String specName;

    /** 原价 */
    private BigDecimal originalPrice;

    /** 现价 */
    private BigDecimal currentPrice;

    /** 价格（对应 PO 的 price） */
    private BigDecimal price;

    /** 价格类型 */
    private String priceType;

    /** 折扣率 */
    private BigDecimal discountRate;

    /** 最低价 */
    private BigDecimal minPrice;

    /** 最高价 */
    private BigDecimal maxPrice;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 库存数量 */
    private Integer stock;

    /** 已售数量 */
    private Integer soldCount;

    /** 状态 */
    private String status;

    /** 状态名称 */
    private String statusName;

    /** 备注 */
    private String remarks;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    public PriceVO() {}

    public Long getPriceId() { return priceId; }
    public void setPriceId(Long priceId) { this.priceId = priceId; }

    public String getPriceCode() { return priceCode; }
    public void setPriceCode(String priceCode) { this.priceCode = priceCode; }

    public String getPriceName() { return priceName; }
    public void setPriceName(String priceName) { this.priceName = priceName; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }

    public Long getSpecId() { return specId; }
    public void setSpecId(Long specId) { this.specId = specId; }

    public String getSpecName() { return specName; }
    public void setSpecName(String specName) { this.specName = specName; }

    public BigDecimal getOriginalPrice() { return originalPrice; }
    public void setOriginalPrice(BigDecimal originalPrice) { this.originalPrice = originalPrice; }

    public BigDecimal getCurrentPrice() { return currentPrice; }
    public void setCurrentPrice(BigDecimal currentPrice) { this.currentPrice = currentPrice; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public String getPriceType() { return priceType; }
    public void setPriceType(String priceType) { this.priceType = priceType; }

    public BigDecimal getDiscountRate() { return discountRate; }
    public void setDiscountRate(BigDecimal discountRate) { this.discountRate = discountRate; }

    public BigDecimal getMinPrice() { return minPrice; }
    public void setMinPrice(BigDecimal minPrice) { this.minPrice = minPrice; }

    public BigDecimal getMaxPrice() { return maxPrice; }
    public void setMaxPrice(BigDecimal maxPrice) { this.maxPrice = maxPrice; }

    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }

    public LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }

    public Integer getStock() { return stock; }
    public void setStock(Integer stock) { this.stock = stock; }

    public Integer getSoldCount() { return soldCount; }
    public void setSoldCount(Integer soldCount) { this.soldCount = soldCount; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getStatusName() { return statusName; }
    public void setStatusName(String statusName) { this.statusName = statusName; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }

    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PriceVO that = (PriceVO) o;
        return Objects.equals(priceId, that.priceId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(priceId);
    }

    @Override
    public String toString() {
        return "PriceVO{" +
                "priceId=" + priceId +
                ", priceCode='" + priceCode + '\'' +
                ", priceName='" + priceName + '\'' +
                ", productId=" + productId +
                ", currentPrice=" + currentPrice +
                ", status='" + status + '\'' +
                '}';
    }
}
