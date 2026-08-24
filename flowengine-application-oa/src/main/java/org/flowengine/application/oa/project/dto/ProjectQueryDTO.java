package org.flowengine.application.oa.project.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 项目查询DTO
 */
public class ProjectQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页条数 */
    private Integer pageSize = 20;

    /** 关键词搜索 */
    private String keyword;

    /** 项目名称 */
    private String name;

    /** 状态(0-未开始 1-进行中 2-暂停 3-已完成 4-已取消) */
    private Integer status;

    /** 类型 */
    private String type;

    /** 负责人ID */
    private String principal;

    /** 负责人姓名 */
    private String principalName;

    /** 负责人部门 */
    private String principalOffice;

    /** 开始时间 */
    private String startTime;

    /** 结束时间 */
    private String endTime;

    /** 开始年份 */
    private String startYear;

    /** 开始月份 */
    private String startMonth;

    /** 排序类型 */
    private String orderByType;

    /** 是否收藏 */
    private String favorites;

    public ProjectQueryDTO() {}

    public Integer getPageNo() { return pageNo; }
    public void setPageNo(Integer pageNo) { this.pageNo = pageNo; }

    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getPrincipal() { return principal; }
    public void setPrincipal(String principal) { this.principal = principal; }

    public String getPrincipalName() { return principalName; }
    public void setPrincipalName(String principalName) { this.principalName = principalName; }

    public String getPrincipalOffice() { return principalOffice; }
    public void setPrincipalOffice(String principalOffice) { this.principalOffice = principalOffice; }

    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }

    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }

    public String getStartYear() { return startYear; }
    public void setStartYear(String startYear) { this.startYear = startYear; }

    public String getStartMonth() { return startMonth; }
    public void setStartMonth(String startMonth) { this.startMonth = startMonth; }

    public String getOrderByType() { return orderByType; }
    public void setOrderByType(String orderByType) { this.orderByType = orderByType; }

    public String getFavorites() { return favorites; }
    public void setFavorites(String favorites) { this.favorites = favorites; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProjectQueryDTO that = (ProjectQueryDTO) o;
        return Objects.equals(pageNo, that.pageNo) &&
                Objects.equals(pageSize, that.pageSize) &&
                Objects.equals(keyword, that.keyword);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pageNo, pageSize, keyword);
    }

    @Override
    public String toString() {
        return "ProjectQueryDTO{" +
                "pageNo=" + pageNo +
                ", pageSize=" + pageSize +
                ", keyword='" + keyword + '\'' +
                ", status=" + status +
                '}';
    }
}
