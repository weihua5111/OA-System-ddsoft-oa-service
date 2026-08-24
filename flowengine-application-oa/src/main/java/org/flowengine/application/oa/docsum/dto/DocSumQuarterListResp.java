package org.flowengine.application.oa.docsum.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 季度工作纪实列表响应
 *
 * @author 陈伟华
 */
public class DocSumQuarterListResp implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码 */
    private Integer pageNo;

    /** 每页条数 */
    private Integer pageSize;

    /** 总记录数 */
    private Long total;

    /** 数据列表 */
    private List<DocSumQuarterVO> list;

    public DocSumQuarterListResp() {
    }

    public Integer getPageNo() {
        return pageNo;
    }

    public void setPageNo(Integer pageNo) {
        this.pageNo = pageNo;
    }

    public Integer getPageSize() {
        return pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }

    public Long getTotal() {
        return total;
    }

    public void setTotal(Long total) {
        this.total = total;
    }

    public List<DocSumQuarterVO> getList() {
        return list;
    }

    public void setList(List<DocSumQuarterVO> list) {
        this.list = list;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DocSumQuarterListResp that = (DocSumQuarterListResp) o;
        return Objects.equals(pageNo, that.pageNo) &&
                Objects.equals(pageSize, that.pageSize) &&
                Objects.equals(total, that.total) &&
                Objects.equals(list, that.list);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pageNo, pageSize, total, list);
    }

    @Override
    public String toString() {
        return "DocSumQuarterListResp{" +
                "pageNo=" + pageNo +
                ", pageSize=" + pageSize +
                ", total=" + total +
                ", list=" + list +
                '}';
    }
}
