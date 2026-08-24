package org.flowengine.application.oa.task.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 任务列表响应
 */
public class TaskListResp implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 任务列表 */
    private List<TaskDetailDTO> list;

    /** 总数 */
    private Long total;

    /** 页码 */
    private Integer pageNo;

    /** 每页条数 */
    private Integer pageSize;

    public TaskListResp() {}

    public List<TaskDetailDTO> getList() { return list; }
    public void setList(List<TaskDetailDTO> list) { this.list = list; }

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
        TaskListResp that = (TaskListResp) o;
        return Objects.equals(list, that.list) && Objects.equals(total, that.total);
    }

    @Override
    public int hashCode() {
        return Objects.hash(list, total);
    }

    @Override
    public String toString() {
        return "TaskListResp{" +
                "list=" + list +
                ", total=" + total +
                ", pageNo=" + pageNo +
                '}';
    }
}
