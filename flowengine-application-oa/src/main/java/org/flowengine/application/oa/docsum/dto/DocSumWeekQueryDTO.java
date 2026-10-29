package org.flowengine.application.oa.docsum.dto;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/**
 * 周工作纪实查询DTO
 *
 * @author 陈伟华
 */
public class DocSumWeekQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页条数 */
    private Integer pageSize = 20;

    /** 用户名 */
    private String userName;

    /** 部门名称 */
    private String deptName;

    /** 年份 */
    private Integer year;

    /** 周次 */
    private Integer week;

    /** 开始日期 */
    private LocalDate startDate;

    /** 结束日期 */
    private LocalDate endDate;

    /** 状态(0-草稿 1-已提交) */
    private Integer status;

    /**
     * ⚠️ 20261029-S-7安全审计标注：本字段可由请求体直接传入（@RequestBody 反序列化），
     * 而当前 service 层并不消费它——这是一个「将来接上就中招」的信任陷阱：
     * 一旦有代码把 query.getCurrentUserId() 当登录身份用于数据过滤/归属，
     * 即等于身份由客户端自报（水平越权）。本仓硬约束：用户身份一律 LoginHelper.getUserId()。
     * 若确需按当前用户过滤，请在 service 层用 LoginHelper 取值，不要读本字段。
     */
    /** 当前用户ID——仅供展示兼容，禁止作为身份判据（见上） */
    private Long currentUserId;

    public DocSumWeekQueryDTO() {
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

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getDeptName() {
        return deptName;
    }

    public void setDeptName(String deptName) {
        this.deptName = deptName;
    }

    public Integer getYear() {
        return year;
    }

    public void setYear(Integer year) {
        this.year = year;
    }

    public Integer getWeek() {
        return week;
    }

    public void setWeek(Integer week) {
        this.week = week;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Long getCurrentUserId() {
        return currentUserId;
    }

    public void setCurrentUserId(Long currentUserId) {
        this.currentUserId = currentUserId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DocSumWeekQueryDTO that = (DocSumWeekQueryDTO) o;
        return Objects.equals(pageNo, that.pageNo) &&
                Objects.equals(pageSize, that.pageSize) &&
                Objects.equals(userName, that.userName) &&
                Objects.equals(deptName, that.deptName) &&
                Objects.equals(year, that.year) &&
                Objects.equals(week, that.week) &&
                Objects.equals(startDate, that.startDate) &&
                Objects.equals(endDate, that.endDate) &&
                Objects.equals(status, that.status) &&
                Objects.equals(currentUserId, that.currentUserId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pageNo, pageSize, userName, deptName, year, week, startDate, endDate, status, currentUserId);
    }

    @Override
    public String toString() {
        return "DocSumWeekQueryDTO{" +
                "pageNo=" + pageNo +
                ", pageSize=" + pageSize +
                ", userName='" + userName + '\'' +
                ", deptName='" + deptName + '\'' +
                ", year=" + year +
                ", week=" + week +
                ", startDate=" + startDate +
                ", endDate=" + endDate +
                ", status=" + status +
                ", currentUserId=" + currentUserId +
                '}';
    }
}
