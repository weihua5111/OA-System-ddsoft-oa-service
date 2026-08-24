package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 产品列表响应
 *
 * @author 陈伟华
 */
public class ProductListResp extends PageDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 产品列表 */
    private List<ProductVO> list;

    public ProductListResp() {}

    public List<ProductVO> getList() { return list; }
    public void setList(List<ProductVO> list) { this.list = list; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        if (!super.equals(o)) return false;
        ProductListResp that = (ProductListResp) o;
        return Objects.equals(list, that.list);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), list);
    }

    @Override
    public String toString() {
        return "ProductListResp{" +
                "list=" + list +
                ", pageNo=" + getPageNo() +
                ", pageSize=" + getPageSize() +
                ", total=" + getTotal() +
                '}';
    }
}
