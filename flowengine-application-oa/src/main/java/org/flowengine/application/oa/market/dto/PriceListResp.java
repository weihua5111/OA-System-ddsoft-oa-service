package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 价格列表响应
 *
 * @author 陈伟华
 */
public class PriceListResp extends PageDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 价格列表 */
    private List<PriceVO> list;

    public PriceListResp() {}

    public List<PriceVO> getList() { return list; }
    public void setList(List<PriceVO> list) { this.list = list; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        if (!super.equals(o)) return false;
        PriceListResp that = (PriceListResp) o;
        return Objects.equals(list, that.list);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), list);
    }

    @Override
    public String toString() {
        return "PriceListResp{" +
                "list=" + list +
                ", pageNo=" + getPageNo() +
                ", pageSize=" + getPageSize() +
                ", total=" + getTotal() +
                '}';
    }
}
