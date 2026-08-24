package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 产品分类创建/更新DTO
 *
 * @author 陈伟华
 */
public class ProductCategoryCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID(更新时传入) */
    private Long categoryId;

    /** 分类编码 */
    private String categoryCode;

    /** 分类名称 */
    private String categoryName;

    /** 父分类ID */
    private Long parentId;

    /** 分类图标 */
    private String icon;

    /** 排序号 */
    private Integer sort;

    /** 状态 */
    private Integer status;

    public ProductCategoryCreateDTO() {}

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }

    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }

    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }

    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }

    /** 排序号（对应 PO 的 sortOrder） */
    private Integer sortOrder;

    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProductCategoryCreateDTO that = (ProductCategoryCreateDTO) o;
        return Objects.equals(categoryId, that.categoryId) &&
                Objects.equals(categoryCode, that.categoryCode) &&
                Objects.equals(categoryName, that.categoryName) &&
                Objects.equals(parentId, that.parentId) &&
                Objects.equals(icon, that.icon) &&
                Objects.equals(sort, that.sort) &&
                Objects.equals(status, that.status);
    }

    @Override
    public int hashCode() {
        return Objects.hash(categoryId, categoryCode, categoryName, parentId, icon, sort, status);
    }

    @Override
    public String toString() {
        return "ProductCategoryCreateDTO{" +
                "categoryId=" + categoryId +
                ", categoryCode='" + categoryCode + '\'' +
                ", categoryName='" + categoryName + '\'' +
                ", parentId=" + parentId +
                ", sort=" + sort +
                ", status=" + status +
                '}';
    }
}
