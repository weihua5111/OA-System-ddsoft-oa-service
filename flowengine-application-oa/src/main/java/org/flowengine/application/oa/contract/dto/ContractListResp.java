package org.flowengine.application.oa.contract.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 合同列表响应
 */
public class ContractListResp implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 合同列表 */
    private List<ContractDetailDTO> list;

    /** 总数 */
    private Long total;

    /** 页码 */
    private Integer pageNo;

    /** 每页条数 */
    private Integer pageSize;

    public ContractListResp() {}

    public List<ContractDetailDTO> getList() { return list; }
    public void setList(List<ContractDetailDTO> list) { this.list = list; }

    public Long getTotal() { return total; }
    public void setTotal(Long total) { this.total = total; }

    public Integer getPageNo() { return pageNo; }
    public void setPageNo(Integer pageNo) { this.pageNo = pageNo; }

    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ContractListResp that = (ContractListResp) o;
        return Objects.equals(list, that.list) && Objects.equals(total, that.total);
    }

    @Override
    public int hashCode() {
        return Objects.hash(list, total);
    }

    @Override
    public String toString() {
        return "ContractListResp{" +
                "list=" + list +
                ", total=" + total +
                ", pageNo=" + pageNo +
                '}';
    }
}
