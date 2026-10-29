package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 产品查询DTO
 *
 * @author 陈伟华
 */
public class ProductQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页条数 */
    private Integer pageSize = 20;

    /** 产品名称 */
    private String productName;

    /** 产品分类ID */
    private Long categoryId;

    /** 状态 */
    private String status;

    /**
     * ⚠️ 20261029-S-7安全审计标注：本字段可由请求体直接传入（@RequestBody 反序列化），
     * 而当前 service 层并不消费它——这是一个「将来接上就中招」的信任陷阱：
     * 一旦有代码把 query.getCurrentUserId() 当登录身份用于数据过滤/归属，
     * 即等于身份由客户端自报（水平越权）。本仓硬约束：用户身份一律 LoginHelper.getUserId()。
     * 若确需按当前用户过滤，请在 service 层用 LoginHelper 取值，不要读本字段。
     */
    /** 当前用户ID——仅供展示兼容，禁止作为身份判据（见上） */
    private Long currentUserId;

    public ProductQueryDTO() {}

    public Integer getPageNo() { return pageNo; }
    public void setPageNo(Integer pageNo) { this.pageNo = pageNo; }

    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }

    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getCurrentUserId() { return currentUserId; }
    public void setCurrentUserId(Long currentUserId) { this.currentUserId = currentUserId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProductQueryDTO that = (ProductQueryDTO) o;
        return Objects.equals(pageNo, that.pageNo) &&
                Objects.equals(pageSize, that.pageSize) &&
                Objects.equals(productName, that.productName) &&
                Objects.equals(categoryId, that.categoryId) &&
                Objects.equals(status, that.status) &&
                Objects.equals(currentUserId, that.currentUserId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pageNo, pageSize, productName, categoryId, status, currentUserId);
    }

    @Override
    public String toString() {
        return "ProductQueryDTO{" +
                "pageNo=" + pageNo +
                ", pageSize=" + pageSize +
                ", productName='" + productName + '\'' +
                ", categoryId=" + categoryId +
                ", status='" + status + '\'' +
                ", currentUserId=" + currentUserId +
                '}';
    }
}
