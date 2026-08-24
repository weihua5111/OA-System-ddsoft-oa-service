package org.flowengine.application.oa.project.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 项目列表响应DTO
 */
public class ProjectListResp implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 项目列表 */
    private List<ProjectItemDTO> list;

    /** 总数 */
    private Long total;

    /** 当前页码 */
    private Integer pageNo;

    /** 每页条数 */
    private Integer pageSize;

    public ProjectListResp() {}

    public List<ProjectItemDTO> getList() { return list; }
    public void setList(List<ProjectItemDTO> list) { this.list = list; }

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
        ProjectListResp that = (ProjectListResp) o;
        return Objects.equals(list, that.list) && Objects.equals(total, that.total);
    }

    @Override
    public int hashCode() {
        return Objects.hash(list, total);
    }

    @Override
    public String toString() {
        return "ProjectListResp{" +
                "list=" + list +
                ", total=" + total +
                ", pageNo=" + pageNo +
                '}';
    }
}
