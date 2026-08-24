package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 产品分类列表响应
 *
 * @author 陈伟华
 */
public class ProductCategoryListResp implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 分类列表 */
    private List<ProductCategoryVO> list;

    public ProductCategoryListResp() {}

    public List<ProductCategoryVO> getList() { return list; }
    public void setList(List<ProductCategoryVO> list) { this.list = list; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProductCategoryListResp that = (ProductCategoryListResp) o;
        return Objects.equals(list, that.list);
    }

    @Override
    public int hashCode() {
        return Objects.hash(list);
    }

    @Override
    public String toString() {
        return "ProductCategoryListResp{" +
                "list=" + list +
                '}';
    }
}
