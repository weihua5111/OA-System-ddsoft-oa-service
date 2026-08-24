package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 价格查询DTO
 *
 * @author 陈伟华
 */
public class PriceQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页条数 */
    private Integer pageSize = 20;

    /** 价格名称 */
    private String priceName;

    /** 产品ID */
    private Long productId;

    /** 状态 */
    private String status;

    public PriceQueryDTO() {}

    public Integer getPageNo() { return pageNo; }
    public void setPageNo(Integer pageNo) { this.pageNo = pageNo; }

    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }

    public String getPriceName() { return priceName; }
    public void setPriceName(String priceName) { this.priceName = priceName; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PriceQueryDTO that = (PriceQueryDTO) o;
        return Objects.equals(pageNo, that.pageNo) &&
                Objects.equals(pageSize, that.pageSize) &&
                Objects.equals(priceName, that.priceName) &&
                Objects.equals(productId, that.productId) &&
                Objects.equals(status, that.status);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pageNo, pageSize, priceName, productId, status);
    }

    @Override
    public String toString() {
        return "PriceQueryDTO{" +
                "pageNo=" + pageNo +
                ", pageSize=" + pageSize +
                ", priceName='" + priceName + '\'' +
                ", productId=" + productId +
                ", status='" + status + '\'' +
                '}';
    }
}
