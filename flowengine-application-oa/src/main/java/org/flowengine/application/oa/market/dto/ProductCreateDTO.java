package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * 产品创建/更新DTO
 *
 * @author 陈伟华
 */
public class ProductCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID(更新时传入) */
    private Long productId;

    /** 产品编码 */
    private String productCode;

    /** 产品名称 */
    private String productName;

    /** 产品分类ID */
    private Long categoryId;

    /** 产品分类名称 */
    private String categoryName;

    /** 产品规格 */
    private String spec;

    /** 单位 */
    private String unit;

    /** 产品图片URL */
    private String imageUrl;

    /** 产品描述 */
    private String description;

    /** 原价 */
    private BigDecimal originalPrice;

    /** 现价 */
    private BigDecimal currentPrice;

    /** 价格（对应 PO 的 price） */
    private BigDecimal price;

    /** 成本价 */
    private BigDecimal costPrice;

    /** 库存数量 */
    private Integer stock;

    /** 排序号 */
    private Integer sort;

    /** 备注 */
    private String remarks;

    /** 状态 */
    private String status;

    public ProductCreateDTO() {}

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public String getProductCode() { return productCode; }
    public void setProductCode(String productCode) { this.productCode = productCode; }

    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public String getSpec() { return spec; }
    public void setSpec(String spec) { this.spec = spec; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getOriginalPrice() { return originalPrice; }
    public void setOriginalPrice(BigDecimal originalPrice) { this.originalPrice = originalPrice; }

    public BigDecimal getCurrentPrice() { return currentPrice; }
    public void setCurrentPrice(BigDecimal currentPrice) { this.currentPrice = currentPrice; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public BigDecimal getCostPrice() { return costPrice; }
    public void setCostPrice(BigDecimal costPrice) { this.costPrice = costPrice; }

    public Integer getStock() { return stock; }
    public void setStock(Integer stock) { this.stock = stock; }

    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProductCreateDTO that = (ProductCreateDTO) o;
        return Objects.equals(productId, that.productId) &&
                Objects.equals(productCode, that.productCode) &&
                Objects.equals(productName, that.productName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(productId, productCode, productName);
    }

    @Override
    public String toString() {
        return "ProductCreateDTO{" +
                "productId=" + productId +
                ", productCode='" + productCode + '\'' +
                ", productName='" + productName + '\'' +
                ", categoryId=" + categoryId +
                ", status='" + status + '\'' +
                '}';
    }
}
