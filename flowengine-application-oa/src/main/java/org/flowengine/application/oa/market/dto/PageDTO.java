package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 分页DTO
 *
 * @author 陈伟华
 */
public class PageDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页条数 */
    private Integer pageSize = 20;

    /** 总记录数 */
    private Long total;

    public PageDTO() {}

    public Integer getPageNo() { return pageNo; }
    public void setPageNo(Integer pageNo) { this.pageNo = pageNo; }

    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }

    public Long getTotal() { return total; }
    public void setTotal(Long total) { this.total = total; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PageDTO that = (PageDTO) o;
        return Objects.equals(pageNo, that.pageNo) &&
                Objects.equals(pageSize, that.pageSize) &&
                Objects.equals(total, that.total);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pageNo, pageSize, total);
    }

    @Override
    public String toString() {
        return "PageDTO{" +
                "pageNo=" + pageNo +
                ", pageSize=" + pageSize +
                ", total=" + total +
                '}';
    }
}
