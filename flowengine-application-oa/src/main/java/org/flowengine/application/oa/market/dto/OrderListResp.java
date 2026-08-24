package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 订单列表响应
 *
 * @author 陈伟华
 */
public class OrderListResp extends PageDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 订单列表 */
    private List<OrderVO> list;

    public OrderListResp() {}

    public List<OrderVO> getList() { return list; }
    public void setList(List<OrderVO> list) { this.list = list; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        if (!super.equals(o)) return false;
        OrderListResp that = (OrderListResp) o;
        return Objects.equals(list, that.list);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), list);
    }

    @Override
    public String toString() {
        return "OrderListResp{" +
                "list=" + list +
                ", pageNo=" + getPageNo() +
                ", pageSize=" + getPageSize() +
                ", total=" + getTotal() +
                '}';
    }
}
