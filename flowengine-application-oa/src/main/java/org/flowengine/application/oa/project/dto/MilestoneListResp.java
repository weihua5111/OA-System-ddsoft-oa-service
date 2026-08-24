package org.flowengine.application.oa.project.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 里程碑列表响应DTO
 */
public class MilestoneListResp implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 里程碑列表 */
    private List<MilestoneItemDTO> list;

    /** 总数 */
    private Long total;

    /** 当前页码 */
    private Integer pageNo;

    /** 每页条数 */
    private Integer pageSize;

    public MilestoneListResp() {}

    public List<MilestoneItemDTO> getList() { return list; }
    public void setList(List<MilestoneItemDTO> list) { this.list = list; }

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
        MilestoneListResp that = (MilestoneListResp) o;
        return Objects.equals(list, that.list) && Objects.equals(total, that.total);
    }

    @Override
    public int hashCode() {
        return Objects.hash(list, total);
    }

    @Override
    public String toString() {
        return "MilestoneListResp{" +
                "list=" + list +
                ", total=" + total +
                ", pageNo=" + pageNo +
                '}';
    }
}
