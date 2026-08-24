package org.flowengine.application.oa.docsum.dto;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 日工作纪实VO
 *
 * @author 陈伟华
 */
public class DocSumDayVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 用户ID */
    private Long userId;

    /** 用户名 */
    private String userName;

    /** 部门ID */
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /** 工作日期 */
    private LocalDate workDate;

    /** 今日完成工作 */
    private String completedWork;

    /** 明日工作计划 */
    private String tomorrowPlan;

    /** 今日问题/心得 */
    private String problems;

    /** 备注 */
    private String remarks;

    /** 状态(0-草稿 1-已提交) */
    private Integer status;

    /** 状态名称 */
    private String statusName;

    /** 提交时间 */
    private LocalDateTime submitTime;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    public DocSumDayVO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public Long getDeptId() {
        return deptId;
    }

    public void setDeptId(Long deptId) {
        this.deptId = deptId;
    }

    public String getDeptName() {
        return deptName;
    }

    public void setDeptName(String deptName) {
        this.deptName = deptName;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public void setWorkDate(LocalDate workDate) {
        this.workDate = workDate;
    }

    public String getCompletedWork() {
        return completedWork;
    }

    public void setCompletedWork(String completedWork) {
        this.completedWork = completedWork;
    }

    public String getTomorrowPlan() {
        return tomorrowPlan;
    }

    public void setTomorrowPlan(String tomorrowPlan) {
        this.tomorrowPlan = tomorrowPlan;
    }

    public String getProblems() {
        return problems;
    }

    public void setProblems(String problems) {
        this.problems = problems;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getStatusName() {
        return statusName;
    }

    public void setStatusName(String statusName) {
        this.statusName = statusName;
    }

    public LocalDateTime getSubmitTime() {
        return submitTime;
    }

    public void setSubmitTime(LocalDateTime submitTime) {
        this.submitTime = submitTime;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DocSumDayVO that = (DocSumDayVO) o;
        return Objects.equals(id, that.id) &&
                Objects.equals(userId, that.userId) &&
                Objects.equals(userName, that.userName) &&
                Objects.equals(deptId, that.deptId) &&
                Objects.equals(deptName, that.deptName) &&
                Objects.equals(workDate, that.workDate) &&
                Objects.equals(completedWork, that.completedWork) &&
                Objects.equals(tomorrowPlan, that.tomorrowPlan) &&
                Objects.equals(problems, that.problems) &&
                Objects.equals(remarks, that.remarks) &&
                Objects.equals(status, that.status) &&
                Objects.equals(statusName, that.statusName) &&
                Objects.equals(submitTime, that.submitTime) &&
                Objects.equals(createTime, that.createTime) &&
                Objects.equals(updateTime, that.updateTime);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, userId, userName, deptId, deptName, workDate, completedWork, tomorrowPlan, problems, remarks, status, statusName, submitTime, createTime, updateTime);
    }

    @Override
    public String toString() {
        return "DocSumDayVO{" +
                "id='" + id + '\'' +
                ", userId=" + userId +
                ", userName='" + userName + '\'' +
                ", deptId=" + deptId +
                ", deptName='" + deptName + '\'' +
                ", workDate=" + workDate +
                ", completedWork='" + completedWork + '\'' +
                ", tomorrowPlan='" + tomorrowPlan + '\'' +
                ", problems='" + problems + '\'' +
                ", remarks='" + remarks + '\'' +
                ", status=" + status +
                ", statusName='" + statusName + '\'' +
                ", submitTime=" + submitTime +
                ", createTime=" + createTime +
                ", updateTime=" + updateTime +
                '}';
    }
}
